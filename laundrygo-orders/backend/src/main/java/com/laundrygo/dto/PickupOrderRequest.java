package com.laundrygo.dto;

public record PickupOrderRequest(String paymentMethod, boolean partialLoss) {}
