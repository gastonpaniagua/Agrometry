package com.agrometry.telemetry.dto;

import com.agrometry.telemetry.model.Connectivity;
import com.agrometry.telemetry.model.OperationalStatus;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Las máquinas sin comunicación también se cuentan en su último estado operativo conocido,
 * porque son dimensiones independientes.
 */
public record FleetOverviewResponse(
        int totalMachines,
        long neverConnected,
        Map<Connectivity, Long> byConnectivity,
        Map<OperationalStatus, Long> byOperationalStatus,
        List<MachineStatusResponse> machines) {

    public static FleetOverviewResponse from(List<MachineStatusResponse> machines) {
        return new FleetOverviewResponse(
                machines.size(),
                machines.stream().filter(machine -> machine.connectivity() == null).count(),
                count(machines, Connectivity.class, MachineStatusResponse::connectivity),
                count(machines, OperationalStatus.class, MachineStatusResponse::operationalStatus),
                machines);
    }

    private static <E extends Enum<E>> Map<E, Long> count(
            List<MachineStatusResponse> machines, Class<E> type, Function<MachineStatusResponse, E> property) {
        Map<E, Long> counts = new EnumMap<>(type);
        for (E value : type.getEnumConstants()) {
            counts.put(value, 0L);
        }
        counts.putAll(machines.stream()
                .map(property)
                .filter(Objects::nonNull)
                .collect(Collectors.groupingBy(Function.identity(), Collectors.counting())));
        return counts;
    }
}
