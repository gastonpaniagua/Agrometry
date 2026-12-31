#!/bin/sh
# Genera el archivo de claves (hasheadas) desde las variables de entorno en cada arranque.
set -eu
: "${MQTT_BACKEND_PASSWORD:?Falta MQTT_BACKEND_PASSWORD}"
: "${MQTT_SIMULATOR_PASSWORD:?Falta MQTT_SIMULATOR_PASSWORD}"

AUTH=/mosquitto/auth
mkdir -p "$AUTH"
rm -f "$AUTH/passwd"
touch "$AUTH/passwd"
chmod 700 "$AUTH" "$AUTH/passwd"
mosquitto_passwd -b "$AUTH/passwd" agrometry-backend "$MQTT_BACKEND_PASSWORD"
mosquitto_passwd -b "$AUTH/passwd" agrometry-simulator "$MQTT_SIMULATOR_PASSWORD"
cp /mosquitto/setup/acl "$AUTH/acl"
chmod 700 "$AUTH/acl"
chown -R mosquitto:mosquitto "$AUTH"

exec mosquitto -c /mosquitto/setup/mosquitto.conf
