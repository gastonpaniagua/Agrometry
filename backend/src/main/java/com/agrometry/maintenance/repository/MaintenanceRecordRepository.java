package com.agrometry.maintenance.repository;

import com.agrometry.maintenance.entity.MaintenanceRecord;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MaintenanceRecordRepository extends JpaRepository<MaintenanceRecord, UUID> {
}
