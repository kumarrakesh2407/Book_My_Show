package com.example.bms.dto;

import java.time.LocalDateTime;
import java.util.List;

import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;


@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BookingDto {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String bookingNumber;
    private LocalDateTime bookingTime;
    private UserDto user;
    private String status;
    private double totalAmount;
    private LocalDateTime cancellationTime;
    private ShowDto show;
    private List<ShowSeatDto> seats;
    private PaymentDto payment;
}
