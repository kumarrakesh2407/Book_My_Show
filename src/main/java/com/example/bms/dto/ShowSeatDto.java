package com.example.bms.dto;


import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ShowSeatDto {

    private Long id;
    private SeatDto seat;
    private String status;
    private Double price;
}
