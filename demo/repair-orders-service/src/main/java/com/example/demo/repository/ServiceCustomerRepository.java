package com.example.demo.repository;
import com.example.demo.entity.ServiceCustomer;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
public interface ServiceCustomerRepository extends JpaRepository<ServiceCustomer, Long> {
    Optional<ServiceCustomer> findByPhone(String phone);
}
