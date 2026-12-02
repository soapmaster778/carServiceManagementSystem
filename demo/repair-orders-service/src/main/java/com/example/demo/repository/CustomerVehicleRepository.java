package com.example.demo.repository;
import com.example.demo.entity.CustomerVehicle;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
public interface CustomerVehicleRepository extends JpaRepository<CustomerVehicle, Long> {
    Optional<CustomerVehicle> findByLicensePlate(String licensePlate);
}
