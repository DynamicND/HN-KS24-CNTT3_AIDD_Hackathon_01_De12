package com.laundrygo.controller;

import com.laundrygo.dto.CustomerReportRow;
import com.laundrygo.service.OrderService;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/reports")
public class ReportController {
  private final OrderService orderService;

  public ReportController(OrderService orderService) {
    this.orderService = orderService;
  }

  @GetMapping("/customers")
  public Map<String, List<CustomerReportRow>> customerReport(@RequestParam(required = false) String from,
      @RequestParam(required = false) String to) {
    return Map.of("customers", orderService.customerReport(from, to));
  }
}
