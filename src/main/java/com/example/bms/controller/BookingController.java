package com.example.bms.controller;

import com.example.bms.dto.BookingDto;
import com.example.bms.dto.BookingRequestDto;
import com.example.bms.service.BookingService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/bookings")
public class BookingController {

    private final BookingService bookingService;

    @Autowired
    public BookingController(BookingService bookingService) {
        this.bookingService = bookingService;
    }

    @PostMapping
    public ResponseEntity<BookingDto> createBooking(
            @Valid @RequestBody BookingRequestDto bookingRequest) {
        return new ResponseEntity<>(
            bookingService.createBooking(bookingRequest), 
            HttpStatus.CREATED
        );
    }

    @GetMapping("/{id}")
    public ResponseEntity<BookingDto> getBookingById(@PathVariable Long id) {
        return ResponseEntity.ok(bookingService.getBookingById(id));
    }

    @GetMapping("/number/{bookingNumber}")
    public ResponseEntity<BookingDto> getBookingByNumber(
            @PathVariable String bookingNumber) {
        return ResponseEntity.ok(bookingService.getBookingByNumber(bookingNumber));
    }

    @GetMapping("/user/{userId}")
    public ResponseEntity<List<BookingDto>> getBookingsByUser(
            @PathVariable Long userId) {
        return ResponseEntity.ok(bookingService.getBookingByUserId(userId));
    }

    @GetMapping
    public ResponseEntity<List<BookingDto>> getAllBookings(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(required = false) Long userId,
            Pageable pageable) {
        
        if (date != null) {
            return ResponseEntity.ok(bookingService.getBookingsByDate(date, pageable));
        } else if (userId != null) {
            return ResponseEntity.ok(bookingService.getBookingByUserId(userId));
        }
        return ResponseEntity.ok(bookingService.getAllBookings(pageable));
    }

    @PutMapping("/{id}/cancel")
    public ResponseEntity<BookingDto> cancelBooking(@PathVariable Long id) {
        return ResponseEntity.ok(bookingService.cancelBooking(id));
    }

    @GetMapping("/check-availability")
    public ResponseEntity<Boolean> checkSeatAvailability(
            @RequestParam Long showId,
            @RequestParam List<Long> seatIds) {
        return ResponseEntity.ok(bookingService.areSeatsAvailable(showId, seatIds));
    }
}
