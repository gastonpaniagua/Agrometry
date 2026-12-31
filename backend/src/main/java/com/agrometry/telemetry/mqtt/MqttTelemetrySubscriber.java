package com.agrometry.telemetry.mqtt;

import com.agrometry.telemetry.config.MqttProperties;
import com.agrometry.telemetry.service.TelemetryMessageHandler;
import java.time.Duration;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import org.eclipse.paho.client.mqttv3.IMqttActionListener;
import org.eclipse.paho.client.mqttv3.IMqttDeliveryToken;
import org.eclipse.paho.client.mqttv3.IMqttToken;
import org.eclipse.paho.client.mqttv3.MqttAsyncClient;
import org.eclipse.paho.client.mqttv3.MqttCallbackExtended;
import org.eclipse.paho.client.mqttv3.MqttConnectOptions;
import org.eclipse.paho.client.mqttv3.MqttException;
import org.eclipse.paho.client.mqttv3.MqttMessage;
import org.eclipse.paho.client.mqttv3.persist.MemoryPersistence;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.SmartLifecycle;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.RecoverableDataAccessException;
import org.springframework.dao.TransientDataAccessException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.TransactionException;

/**
 * Recibe la telemetría con entrega "al menos una vez": QoS 1, sesión persistente y confirmación
 * manual después de guardar. Los reenvíos que eso provoca los absorbe la clave única de la tabla.
 */
@Component
public class MqttTelemetrySubscriber implements SmartLifecycle, MqttCallbackExtended {

    private static final Logger log = LoggerFactory.getLogger(MqttTelemetrySubscriber.class);
    private static final int QOS_AT_LEAST_ONCE = 1;
    private static final Duration RETRY_DELAY = Duration.ofSeconds(5);

    private final MqttProperties properties;
    private final TelemetryMessageHandler messageHandler;

    private volatile boolean running;
    private volatile boolean subscribed;
    private MqttAsyncClient client;
    private ScheduledExecutorService connector;

    public MqttTelemetrySubscriber(MqttProperties properties, TelemetryMessageHandler messageHandler) {
        this.properties = properties;
        this.messageHandler = messageHandler;
    }

    @Override
    public void start() {
        try {
            client = new MqttAsyncClient(properties.uri(), properties.clientId(), new MemoryPersistence());
        } catch (MqttException exception) {
            throw new IllegalStateException("No se pudo crear el cliente MQTT", exception);
        }
        client.setManualAcks(true);
        client.setCallback(this);
        connector = Executors.newSingleThreadScheduledExecutor(
                Thread.ofPlatform().daemon().name("mqtt-connector").factory());
        running = true;
        connector.execute(this::connect);
    }

    @Override
    public void stop() {
        running = false;
        subscribed = false;
        connector.shutdownNow();
        try {
            if (client.isConnected()) {
                client.disconnect().waitForCompletion(RETRY_DELAY.toMillis());
            }
            client.close(true);
        } catch (MqttException exception) {
            log.debug("El cliente MQTT no se cerró limpiamente", exception);
        }
    }

    @Override
    public boolean isRunning() {
        return running;
    }

    public boolean isSubscribed() {
        return subscribed;
    }

    // Paho reconecta solo después de la primera conexión exitosa; hasta entonces se reintenta acá.
    private void connect() {
        MqttConnectOptions options = new MqttConnectOptions();
        options.setUserName(properties.username());
        options.setPassword(properties.password().toCharArray());
        options.setCleanSession(false);
        options.setAutomaticReconnect(true);
        options.setMaxReconnectDelay((int) Duration.ofSeconds(30).toMillis());
        try {
            client.connect(options).waitForCompletion();
        } catch (MqttException exception) {
            if (running) {
                log.warn("No se pudo conectar al broker MQTT, se reintenta en {} s: {}",
                        RETRY_DELAY.toSeconds(), exception.getMessage());
                connector.schedule(this::connect, RETRY_DELAY.toMillis(), TimeUnit.MILLISECONDS);
            }
        }
    }

    @Override
    public void connectComplete(boolean reconnect, String serverUri) {
        try {
            client.subscribe(properties.topic(), QOS_AT_LEAST_ONCE, null, new IMqttActionListener() {
                @Override
                public void onSuccess(IMqttToken token) {
                    subscribed = true;
                    log.info("Suscripto a {} en {}", properties.topic(), serverUri);
                }

                @Override
                public void onFailure(IMqttToken token, Throwable exception) {
                    log.error("El broker rechazó la suscripción a {}", properties.topic(), exception);
                }
            });
        } catch (MqttException exception) {
            log.error("No se pudo solicitar la suscripción a {}", properties.topic(), exception);
        }
    }

    @Override
    public void connectionLost(Throwable cause) {
        subscribed = false;
        log.warn("Se perdió la conexión con el broker MQTT: {}", cause == null ? "sin detalle" : cause.getMessage());
    }

    @Override
    public void messageArrived(String topic, MqttMessage message) throws MqttException {
        if (process(topic, message.getPayload())) {
            client.messageArrivedComplete(message.getId(), message.getQos());
        }
    }

    @Override
    public void deliveryComplete(IMqttDeliveryToken token) {
        // El backend no publica mensajes.
    }

    /** Devuelve false solo si la aplicación se detuvo antes de guardar: sin confirmar, el broker reenvía. */
    private boolean process(String topic, byte[] payload) {
        while (running) {
            try {
                messageHandler.handle(topic, payload);
                return true;
            } catch (TransientDataAccessException | RecoverableDataAccessException
                    | DataAccessResourceFailureException | TransactionException exception) {
                log.warn("Base de datos no disponible, se reintenta el mensaje en {} s", RETRY_DELAY.toSeconds());
                if (!waitBeforeRetry()) {
                    return false;
                }
            } catch (RuntimeException exception) {
                log.error("Error inesperado, se descarta el mensaje de {} ({} bytes)",
                        topic, payload.length, exception);
                return true;
            }
        }
        return false;
    }

    private static boolean waitBeforeRetry() {
        try {
            Thread.sleep(RETRY_DELAY);
            return true;
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            return false;
        }
    }
}
