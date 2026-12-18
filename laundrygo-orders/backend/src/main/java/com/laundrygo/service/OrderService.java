package com.laundrygo.service;

import com.laundrygo.dto.CreateOrderRequest;
import com.laundrygo.dto.PickupOrderRequest;
import com.laundrygo.dto.CustomerReportRow;
import com.laundrygo.model.PaymentMethod;
import com.laundrygo.exception.ApiException;
import com.laundrygo.model.Customer;
import com.laundrygo.model.LaundryOrder;
import com.laundrygo.model.OrderStatus;
import com.laundrygo.model.ServiceCode;
import com.laundrygo.model.RescheduleLog;
import com.laundrygo.model.ServiceType;
import com.laundrygo.repository.CustomerRepository;
import com.laundrygo.repository.LaundryOrderRepository;
import com.laundrygo.repository.ServiceTypeRepository;
import com.laundrygo.repository.RescheduleLogRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.time.temporal.ChronoUnit;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class OrderService {
  public static final int MIN_WEIGHT_KG = 1;
  public static final int MAX_WEIGHT_KG = 20;

  private final LaundryOrderRepository orderRepository;
  private final CustomerRepository customerRepository;
  private final ServiceTypeRepository serviceTypeRepository;
  private final RescheduleLogRepository rescheduleLogRepository;
  private final EntityManager entityManager;
  private final String configuredToday;

  public OrderService(
      LaundryOrderRepository orderRepository,
      CustomerRepository customerRepository,
      ServiceTypeRepository serviceTypeRepository,
      RescheduleLogRepository rescheduleLogRepository,
      EntityManager entityManager,
      @Value("${laundrygo.today:2026-12-22}") String configuredToday) {
    this.orderRepository = orderRepository;
    this.customerRepository = customerRepository;
    this.serviceTypeRepository = serviceTypeRepository;
    this.rescheduleLogRepository = rescheduleLogRepository;
    this.entityManager = entityManager;
    this.configuredToday = configuredToday;
  }

  public LocalDate getToday() {
    return LocalDate.parse(configuredToday);
  }

  public LocalDate parseStrictDate(String rawDate, String fieldName) {
    if (rawDate == null || !rawDate.matches("^\\d{4}-\\d{2}-\\d{2}$")) {
      throw new ApiException(HttpStatus.BAD_REQUEST, fieldName + " must be a valid YYYY-MM-DD date");
    }
    try {
      LocalDate date = LocalDate.parse(rawDate);
      if (date.getYear() < 1) {
        throw new ApiException(HttpStatus.BAD_REQUEST, fieldName + " is not a valid calendar date");
      }
      return date;
    } catch (DateTimeParseException ex) {
      throw new ApiException(HttpStatus.BAD_REQUEST, fieldName + " is not a valid calendar date");
    }
  }

  public List<ServiceType> listServiceTypes() {
    return serviceTypeRepository.findAllByOrderByIdAsc();
  }

  public List<Customer> listCustomers() {
    return customerRepository.findAllByOrderByIdAsc();
  }

  public List<LaundryOrder> listOrders(String statusFilter, String serviceTypeFilter, String washDateFilter) {
    List<LaundryOrder> orders = orderRepository.findAllByOrderByIdAsc();
    if (statusFilter != null && !statusFilter.isEmpty()) {
      OrderStatus status;
      try {
        status = OrderStatus.valueOf(statusFilter);
      } catch (IllegalArgumentException ex) {
        throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid status filter");
      }
      orders = orders.stream().filter(order -> order.getStatus() == status).toList();
    }
    if (serviceTypeFilter != null && !serviceTypeFilter.isEmpty()) {
      ServiceCode code;
      try {
        code = ServiceCode.valueOf(serviceTypeFilter);
      } catch (IllegalArgumentException ex) {
        throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid serviceType filter");
      }
      orders = orders.stream().filter(order -> order.getServiceType().getCode() == code).toList();
    }
    if (washDateFilter != null && !washDateFilter.isEmpty()) {
      LocalDate date = parseStrictDate(washDateFilter, "washDate");
      orders = orders.stream().filter(order -> order.getWashDate().equals(date)).toList();
    }
    return orders;
  }

  private LaundryOrder findOrder(Long orderId) {
    return orderRepository.findById(orderId)
        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Order not found"));
  }

  private LaundryOrder findOrderForUpdate(Long orderId) {
    return orderRepository.findForUpdate(orderId)
        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Order not found"));
  }

  @Transactional
  public LaundryOrder markReady(Long orderId) {
    LaundryOrder order = findOrderForUpdate(orderId);
    if (order.getStatus() != OrderStatus.RECEIVED || order.getWashDate().isAfter(getToday())) {
      throw new ApiException(HttpStatus.CONFLICT, "Only received orders whose wash date has arrived can be marked ready");
    }
    order.setStatus(OrderStatus.READY);
    order.setPickupDeadline(getToday().plusDays(2));
    return orderRepository.save(order);
  }

  /** Kilograms already booked for one service type on one wash day. CANCELLED orders do not use machines. */
  private int bookedKg(Long serviceTypeId, LocalDate washDate, Long ignoredOrderId) {
    return orderRepository.findByServiceTypeIdAndWashDateAndStatusNot(serviceTypeId, washDate, OrderStatus.CANCELLED)
        .stream()
        .filter(other -> !other.getId().equals(ignoredOrderId))
        .mapToInt(LaundryOrder::getWeightKg)
        .sum();
  }

  private boolean exceedsCapacity(ServiceType serviceType, LocalDate washDate, int weightKg, Long ignoredOrderId) {
    return bookedKg(serviceType.getId(), washDate, ignoredOrderId) + weightKg > serviceType.getDailyCapacityKg();
  }

  @Transactional(isolation = Isolation.READ_COMMITTED)
  public LaundryOrder createOrder(CreateOrderRequest request) {
    if (request == null || request.getCustomerId() == null) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "customerId is required");
    }
    ServiceCode code;
    try {
      code = ServiceCode.valueOf(String.valueOf(request.getServiceType()));
    } catch (IllegalArgumentException ex) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "serviceType must be WASH_FOLD, DRY_CLEAN or BEDDING");
    }
    Integer weightKg = request.getWeightKg();
    if (weightKg == null || weightKg < MIN_WEIGHT_KG || weightKg > MAX_WEIGHT_KG) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "weightKg must be a whole number from 1 to 20");
    }
    LocalDate washDate = parseStrictDate(request.getWashDate(), "washDate");
    if (washDate.isBefore(getToday())) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "washDate cannot be in the past");
    }
    Customer customer = customerRepository.findById(request.getCustomerId())
        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Customer not found"));
    ServiceType serviceType = serviceTypeRepository.findByCode(code)
        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Service type not found"));
    entityManager.refresh(serviceType, LockModeType.PESSIMISTIC_WRITE);
    if (exceedsCapacity(serviceType, washDate, weightKg, -1L)) {
      throw new ApiException(HttpStatus.CONFLICT, "Daily machine capacity of this service is full on that day");
    }

    LaundryOrder order = new LaundryOrder();
    order.setCustomer(customer);
    order.setServiceType(serviceType);
    order.setWeightKg(weightKg);
    order.setWashDate(washDate);
    order.setWashFee(weightKg * serviceType.getPricePerKg());
    order.setStatus(OrderStatus.RECEIVED);
    return orderRepository.save(order);
  }

  public Map<String, Object> getOrderDetail(Long orderId) {
    return Map.of("order", findOrder(orderId), "history", rescheduleLogRepository.findByOrderIdOrderByIdAsc(orderId));
  }

  private long holdingFee(long days) {
    return days <= 0 ? 0 : 6000 + 9000 * (days - 1);
  }

  @Transactional(isolation = Isolation.READ_COMMITTED)
  public Map<String, Object> rescheduleOrder(Long orderId, String rawDate) {
    LaundryOrder order = findOrderForUpdate(orderId);
    if (order.getStatus() != OrderStatus.RECEIVED) {
      throw new ApiException(HttpStatus.CONFLICT, "Only RECEIVED orders can be rescheduled");
    }
    LocalDate newDate = parseStrictDate(rawDate, "newWashDate");
    LocalDate oldDate = order.getWashDate();
    long movedDays = ChronoUnit.DAYS.between(oldDate, newDate);
    if (movedDays < 1 || movedDays > 5) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "newWashDate must be 1 to 5 days after washDate");
    }
    if (!oldDate.isAfter(getToday())) {
      throw new ApiException(HttpStatus.CONFLICT, "Only received orders with a future wash date can be rescheduled");
    }
    if (order.getRescheduleCount() >= 2) {
      throw new ApiException(HttpStatus.CONFLICT, "Maximum reschedule limit (2) reached");
    }
    entityManager.refresh(order.getServiceType(), LockModeType.PESSIMISTIC_WRITE);
    if (exceedsCapacity(order.getServiceType(), newDate, order.getWeightKg(), orderId)) {
      throw new ApiException(HttpStatus.CONFLICT, "Daily capacity of this service is full on the new day");
    }
    int fee = Math.toIntExact(holdingFee(movedDays));
    order.setWashDate(newDate);
    order.setRescheduleCount(order.getRescheduleCount() + 1);
    order.setRescheduleFee(order.getRescheduleFee() + fee);
    orderRepository.save(order);
    rescheduleLogRepository.save(new RescheduleLog(orderId, oldDate, newDate, (int) movedDays, fee, getToday()));
    return Map.of("order", order, "fee", fee, "history", rescheduleLogRepository.findByOrderIdOrderByIdAsc(orderId));
  }

  @Transactional
  public LaundryOrder pickupOrder(Long orderId, PickupOrderRequest request) {
    LaundryOrder order = findOrderForUpdate(orderId);
    PaymentMethod paymentMethod;
    try {
      paymentMethod = PaymentMethod.valueOf(request == null ? "" : String.valueOf(request.paymentMethod()));
    } catch (IllegalArgumentException ex) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "paymentMethod must be CASH or CARD");
    }
    if (order.getStatus() != OrderStatus.READY) {
      throw new ApiException(HttpStatus.CONFLICT, "Only READY orders can be picked up");
    }
    if (request.partialLoss()) {
      throw new ApiException(HttpStatus.CONFLICT, "Partial loss: resolve the issue before confirming pickup");
    }
    LocalDate today = getToday();
    long lateDays = Math.max(0, ChronoUnit.DAYS.between(order.getPickupDeadline(), today));
    int storageFee = (int) Math.min(holdingFee(lateDays), order.getWashFee());
    int earned = lateDays == 0 ? order.getWashFee() / 10000 : 0;
    Customer customer = order.getCustomer();
    entityManager.refresh(customer, LockModeType.PESSIMISTIC_WRITE);
    customer.setPoints(customer.getPoints() + earned);
    order.setStorageFee(storageFee);
    order.setPointsEarned(earned);
    order.setPaymentMethod(paymentMethod);
    order.setPickedUpDate(today);
    order.setStatus(OrderStatus.PICKED_UP);
    return orderRepository.save(order);
  }

  public List<CustomerReportRow> customerReport(String rawFrom, String rawTo) {
    LocalDate from = parseStrictDate(rawFrom, "from");
    LocalDate to = parseStrictDate(rawTo, "to");
    if (from.isAfter(to)) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "from must be on or before to");
    }
    Map<Long, CustomerReportRow> rows = new TreeMap<>();
    for (LaundryOrder order : orderRepository.findByStatusAndPickedUpDateBetween(OrderStatus.PICKED_UP, from, to)) {
      Customer customer = order.getCustomer();
      CustomerReportRow previous = rows.getOrDefault(customer.getId(), new CustomerReportRow(customer.getId(), customer.getName(), 0, 0, 0));
      int late = order.getPickedUpDate().isAfter(order.getPickupDeadline()) ? 1 : 0;
      long amount = (long) order.getWashFee() + order.getRescheduleFee() + order.getStorageFee();
      rows.put(customer.getId(), new CustomerReportRow(customer.getId(), customer.getName(), previous.orderCount() + 1,
          previous.lateCount() + late, previous.totalAmount() + amount));
    }
    return List.copyOf(rows.values());
  }
}
