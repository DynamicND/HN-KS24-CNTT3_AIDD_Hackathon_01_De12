package com.laundrygo.model;

import jakarta.persistence.*;
import java.time.LocalDate;

@Entity
@Table(name = "reschedule_logs")
public class RescheduleLog {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "order_id", nullable = false)
  private Long orderId;

  @Column(name = "old_wash_date", nullable = false)
  private LocalDate oldWashDate;

  @Column(name = "new_wash_date", nullable = false)
  private LocalDate newWashDate;

  @Column(name = "moved_days", nullable = false)
  private int movedDays;

  @Column(nullable = false)
  private int fee;

  @Column(name = "created_at", nullable = false)
  private LocalDate createdAt;

  protected RescheduleLog() {}

  public RescheduleLog(Long orderId, LocalDate oldWashDate, LocalDate newWashDate, int movedDays, int fee, LocalDate createdAt) {
    this.orderId = orderId;
    this.oldWashDate = oldWashDate;
    this.newWashDate = newWashDate;
    this.movedDays = movedDays;
    this.fee = fee;
    this.createdAt = createdAt;
  }

  public Long getId() { return id; }
  public Long getOrderId() { return orderId; }
  public LocalDate getOldWashDate() { return oldWashDate; }
  public LocalDate getNewWashDate() { return newWashDate; }
  public int getMovedDays() { return movedDays; }
  public int getFee() { return fee; }
  public LocalDate getCreatedAt() { return createdAt; }
}
