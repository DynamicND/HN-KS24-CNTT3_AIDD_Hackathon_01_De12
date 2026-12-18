package com.laundrygo.repository;

import com.laundrygo.model.LaundryOrder;
import com.laundrygo.model.OrderStatus;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
import java.util.Optional;

public interface LaundryOrderRepository extends JpaRepository<LaundryOrder, Long> {
  List<LaundryOrder> findAllByOrderByIdAsc();

  List<LaundryOrder> findByServiceTypeIdAndWashDateAndStatusNot(Long serviceTypeId, LocalDate washDate, OrderStatus status);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select o from LaundryOrder o where o.id = :id")
  Optional<LaundryOrder> findForUpdate(@Param("id") Long id);

  List<LaundryOrder> findByStatusAndPickedUpDateBetween(OrderStatus status, LocalDate from, LocalDate to);
}
