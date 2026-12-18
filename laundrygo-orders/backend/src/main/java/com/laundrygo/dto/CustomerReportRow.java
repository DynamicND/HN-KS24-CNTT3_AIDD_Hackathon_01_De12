package com.laundrygo.dto;

public record CustomerReportRow(Long customerId, String customerName, int orderCount, int lateCount, long totalAmount) {}
