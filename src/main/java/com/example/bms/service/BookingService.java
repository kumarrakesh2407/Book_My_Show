package com.example.bms.service;

import com.example.bms.dto.*;
import com.example.bms.exception.IllegalOperationException;
import com.example.bms.exception.ResourceNotFoundException;
import com.example.bms.exception.SeatUnavailableException;
import com.example.bms.model.*;
import com.example.bms.repository.*;
import org.springframework.transaction.annotation.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class BookingService {
    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(BookingService.class);
    private static final String BOOKING_CONFIRMED = "CONFIRMED";
    private static final String BOOKING_CANCELLED = "CANCELLED";
    private static final String SEAT_AVAILABLE = "AVAILABLE";
    private static final String SEAT_LOCKED = "LOCKED";
    private static final String SEAT_BOOKED = "BOOKED";
    private static final long SEAT_LOCK_TIMEOUT_MINUTES = 15;

    private final UserRepository userRepository;
    private final ShowRepository showRepository;
    private final ShowSeatRepository showSeatRepository;
    private final BookingRepository bookingRepository;
    private final ShowService showService;


    @Transactional(rollbackFor = Exception.class)
    public BookingDto createBooking(BookingRequestDto bookingRequest) {
        log.info("Creating booking for user: {}, show: {}",
                bookingRequest.getUserId(), bookingRequest.getShowId());

        validateBookingRequest(bookingRequest);

        User user = userRepository.findById(bookingRequest.getUserId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + bookingRequest.getUserId()));

        Show show = showRepository.findById(bookingRequest.getShowId())
                .orElseThrow(() -> new ResourceNotFoundException("Show not found with id: " + bookingRequest.getShowId()));

        // Validate show timing (don't allow booking for past shows or too far in advance)
        validateShowTiming(show);

        // Get seats with pessimistic write lock to prevent concurrent modifications
        List<ShowSeat> selectedSeats = showSeatRepository.findAllByIdWithLock(bookingRequest.getSeatIds());

        validateSeatSelection(selectedSeats, bookingRequest.getSeatIds(), show.getId());

        // Lock seats temporarily
        LocalDateTime lockTime = LocalDateTime.now();
        selectedSeats.forEach(seat -> {
            seat.setStatus(SEAT_LOCKED);
            seat.setLockedAt(lockTime);
        });
        showSeatRepository.saveAll(selectedSeats);

        try {
            // Calculate total amount with any applicable discounts
            double totalAmount = calculateTotalAmount(selectedSeats, user);

            // Process payment
            Payment payment = processPayment(bookingRequest.getPaymentMethod(), totalAmount);

            // Create and save booking
            Booking booking = createAndSaveBooking(user, show, selectedSeats, totalAmount, payment);

            // Update seat status to booked
            updateSeatStatus(selectedSeats, booking, SEAT_BOOKED);

            log.info("Booking created successfully. Booking ID: {}", booking.getId());
            return mapToBookingDto(booking, selectedSeats);

        } catch (Exception e) {
            // Release locked seats in case of any error
            releaseLockedSeats(selectedSeats);
            log.error("Error creating booking: {}", e.getMessage(), e);
            throw new IllegalOperationException("Failed to create booking: " + e.getMessage());
        }
    }

    private void validateBookingRequest(BookingRequestDto request) {
        if (request == null) {
            throw new IllegalArgumentException("Booking request cannot be null");
        }
        if (request.getSeatIds() == null || request.getSeatIds().isEmpty()) {
            throw new IllegalArgumentException("At least one seat must be selected");
        }
        if (request.getUserId() == null) {
            throw new IllegalArgumentException("User ID is required");
        }
        if (request.getShowId() == null) {
            throw new IllegalArgumentException("Show ID is required");
        }
    }

    private void validateShowTiming(Show show) {
        LocalDateTime now = LocalDateTime.now();
        if (show.getStartTime().isBefore(now.plusMinutes(30))) {
            throw new IllegalOperationException("Cannot book seats less than 30 minutes before showtime");
        }
        if (show.getStartTime().isAfter(now.plusDays(30))) {
            throw new IllegalOperationException("Cannot book seats more than 30 days in advance");
        }
    }

    private void validateSeatSelection(List<ShowSeat> selectedSeats, List<Long> requestedSeatIds, Long showId) {
        // Check if all requested seats exist
        if (selectedSeats.size() != requestedSeatIds.size()) {
            Set<Long> foundSeatIds = selectedSeats.stream()
                    .map(seat -> seat.getSeat().getId())
                    .collect(Collectors.toSet());

            String missingSeats = requestedSeatIds.stream()
                    .filter(id -> !foundSeatIds.contains(id))
                    .map(String::valueOf)
                    .collect(Collectors.joining(", "));

            throw new ResourceNotFoundException("One or more requested seats not found: " + missingSeats);
        }

        // Check seat availability and validate show
        List<String> unavailableSeats = new ArrayList<>();
        List<String> wrongShowSeats = new ArrayList<>();

        for (ShowSeat seat : selectedSeats) {
            if (!SEAT_AVAILABLE.equals(seat.getStatus())) {
                if (SEAT_LOCKED.equals(seat.getStatus())) {
                    // Check if the lock has expired
                    if (seat.getLockedAt() != null &&
                        Duration.between(seat.getLockedAt(), LocalDateTime.now()).toMinutes() > SEAT_LOCK_TIMEOUT_MINUTES) {
                        // Lock expired, consider seat as available
                        seat.setStatus(SEAT_AVAILABLE);
                        seat.setLockedAt(null);
                    } else {
                        unavailableSeats.add(seat.getSeat().getSeatNumber());
                    }
                } else {
                    unavailableSeats.add(seat.getSeat().getSeatNumber());
                }
            }

            if (!seat.getShow().getId().equals(showId)) {
                wrongShowSeats.add(seat.getSeat().getSeatNumber());
            }
        }

        // Collect all validation errors
        List<String> errors = new ArrayList<>();
        if (!unavailableSeats.isEmpty()) {
            errors.add("The following seats are not available: " + String.join(", ", unavailableSeats));
        }
        if (!wrongShowSeats.isEmpty()) {
            errors.add("The following seats are not for the selected show: " + String.join(", ", wrongShowSeats));
        }

        if (!errors.isEmpty()) {
            throw new SeatUnavailableException(String.join(" ", errors));
        }
    }

    private double calculateTotalAmount(List<ShowSeat> seats, User user) {
        double baseAmount = seats.stream()
                .mapToDouble(ShowSeat::getPrice)
                .sum();

        // Apply any applicable discounts here (e.g., for premium users, bulk booking, etc.)
        // Example: if (user.isPremium()) { baseAmount *= 0.9; } // 10% discount for premium users

        return Math.max(0, baseAmount);
    }

    private Payment processPayment(String paymentMethod, double amount) {
        // In a real application, integrate with a payment gateway here
        Payment payment = new Payment();
        payment.setAmount(amount);
        payment.setPaymentTime(LocalDateTime.now());
        payment.setPaymentMethod(paymentMethod);
        payment.setStatus("SUCCESS");
        payment.setTransactionId(UUID.randomUUID().toString());

        // Simulate payment processing
        try {
            // In a real app, this would call a payment service
            Thread.sleep(1000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalOperationException("Payment processing was interrupted");
        }

        return payment;
    }

    private Booking createAndSaveBooking(User user, Show show, List<ShowSeat> seats, double totalAmount, Payment payment) {
        Booking booking = new Booking();
        booking.setUser(user);
        booking.setShow(show);
        booking.setBookingTime(LocalDateTime.now());
        booking.setStatus(BOOKING_CONFIRMED);
        booking.setTotalAmount(totalAmount);
        booking.setBookingNumber(generateBookingNumber());
        booking.setPayment(payment);

        try {
            return bookingRepository.save(booking);
        } catch (DataIntegrityViolationException e) {
            throw new IllegalOperationException("A booking with this number already exists");
        }
    }

    private String generateBookingNumber() {
        return "B" + UUID.randomUUID().toString().replace("-", "").substring(0, 9).toUpperCase();
    }

    private void updateSeatStatus(List<ShowSeat> seats, Booking booking, String status) {
        seats.forEach(seat -> {
            seat.setStatus(status);
            seat.setBooking(booking);
            seat.setLockedAt(null);
        });
        showSeatRepository.saveAll(seats);
    }

    private void releaseLockedSeats(List<ShowSeat> seats) {
        seats.stream()
            .filter(seat -> SEAT_LOCKED.equals(seat.getStatus()))
            .forEach(seat -> {
                seat.setStatus(SEAT_AVAILABLE);
                seat.setLockedAt(null);
            });
        showSeatRepository.saveAll(seats);
    }


    @Transactional(readOnly = true)
    public BookingDto getBookingById(Long id) {
        if (id == null || id <= 0) {
            throw new IllegalArgumentException("Invalid booking ID");
        }

        log.debug("Fetching booking with ID: {}", id);

        Booking booking = bookingRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found with id: " + id));

        List<ShowSeat> seats = showSeatRepository.findByBookingId(booking.getId());

        // Eagerly fetch required associations
        if (booking.getUser() == null || booking.getShow() == null || booking.getPayment() == null) {
            throw new IllegalStateException("Incomplete booking data for ID: " + id);
        }

        return mapToBookingDto(booking, seats);
    }



    @Transactional(readOnly = true)
    public BookingDto getBookingByNumber(String bookingNumber) {
        if (bookingNumber == null || bookingNumber.trim().isEmpty()) {
            throw new IllegalArgumentException("Booking number cannot be null or empty");
        }

        log.debug("Fetching booking with number: {}", bookingNumber);

        Booking booking = bookingRepository.findByBookingNumber(bookingNumber)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found with number: " + bookingNumber));

        List<ShowSeat> seats = showSeatRepository.findByBookingId(booking.getId());

        return mapToBookingDto(booking, seats);
    }


    @Transactional(readOnly = true)
    public List<BookingDto> getBookingsByUserId(Long userId, boolean includeCancelled) {
        if (userId == null || userId <= 0) {
            throw new IllegalArgumentException("Invalid user ID");
        }

        log.debug("Fetching bookings for user ID: {}", userId);

        // Check if user exists
        if (!userRepository.existsById(userId)) {
            throw new ResourceNotFoundException("User not found with id: " + userId);
        }

        List<Booking> bookings = includeCancelled ?
            bookingRepository.findByUserId(userId) :
            bookingRepository.findByUserIdAndStatusNot(userId, BOOKING_CANCELLED);

        if (bookings.isEmpty()) {
            return Collections.emptyList();
        }

        // Fetch all seats for all bookings in one query
        List<Long> bookingIds = bookings.stream()
                .map(Booking::getId)
                .collect(Collectors.toList());

        Map<Long, List<ShowSeat>> seatsByBookingId = showSeatRepository.findByBookingIdIn(bookingIds)
                .stream()
                .collect(Collectors.groupingBy(seat -> seat.getBooking().getId()));

        // Map bookings to DTOs with their respective seats
        return bookings.stream()
                .map(booking -> {
                    List<ShowSeat> seats = seatsByBookingId.getOrDefault(booking.getId(), Collections.emptyList());
                    return mapToBookingDto(booking, seats);
                })
                .sorted(Comparator.comparing(BookingDto::getBookingTime).reversed())
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<BookingDto> getBookingByUserId(Long userId) {
        return getBookingsByUserId(userId, false);
    }

    @Transactional(readOnly = true)
    public List<BookingDto> getBookingsByUserId(Long userId) {
        return getBookingsByUserId(userId, true);
    }


    @Transactional(rollbackFor = Exception.class)
    public BookingDto cancelBooking(Long id) {
        return cancelBooking(id, true);
    }

    @Transactional(rollbackFor = Exception.class)
    public BookingDto cancelBooking(Long id, boolean refundEligible) {
        if (id == null || id <= 0) {
            throw new IllegalArgumentException("Invalid booking ID");
        }

        log.info("Processing cancellation for booking ID: {}", id);

        // Use pessimistic lock to prevent concurrent modifications
        Booking booking = bookingRepository.findByIdWithLock(id)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found with id: " + id));

        validateBookingForCancellation(booking);

        // Mark booking as cancelled
        booking.setStatus(BOOKING_CANCELLED);
        booking.setCancellationTime(LocalDateTime.now());

        try {
            // Release seats with pessimistic lock to prevent concurrent modifications
            List<ShowSeat> seats = showSeatRepository.findByBookingId(booking.getId());
            releaseSeats(seats);

            // Process refund if applicable
            if (refundEligible && booking.getPayment() != null) {
                processRefund(booking.getPayment());
            }

            // Save changes
            Booking updatedBooking = bookingRepository.save(booking);
            showSeatRepository.saveAll(seats);

            log.info("Booking {} cancelled successfully", id);
            return mapToBookingDto(updatedBooking, seats);
            
        } catch (Exception e) {
            log.error("Error cancelling booking: {}", e.getMessage(), e);
            throw new IllegalOperationException("Failed to cancel booking: " + e.getMessage());
        }
    }

    private void validateBookingForCancellation(Booking booking) {
        if (booking == null) {
            throw new IllegalArgumentException("Booking cannot be null");
        }
        
        // Check if already cancelled
        if (BOOKING_CANCELLED.equals(booking.getStatus())) {
            throw new IllegalOperationException("Booking is already cancelled");
        }

        // Check if show exists and has started
        if (booking.getShow() == null) {
            throw new IllegalStateException("Invalid booking: no associated show");
        }
        
        if (booking.getShow().getStartTime() == null) {
            throw new IllegalStateException("Invalid show: no start time specified");
        }

        // Check if show has already started
        if (booking.getShow().getStartTime().isBefore(LocalDateTime.now())) {
            throw new IllegalOperationException("Cannot cancel booking after show has started");
        }

        // Check if cancellation is allowed based on show timing (e.g., at least 1 hour before show)
        LocalDateTime cancellationDeadline = booking.getShow().getStartTime().minusHours(1);
        if (LocalDateTime.now().isAfter(cancellationDeadline)) {
            throw new IllegalOperationException("Cancellation is not allowed less than 1 hour before showtime");
        }
    }

    private void releaseSeats(List<ShowSeat> seats) {
        if (seats == null) {
            return;
        }
        
        seats.forEach(seat -> {
            if (seat != null) {
                seat.setStatus(SEAT_AVAILABLE);
                seat.setBooking(null);
                seat.setLockedAt(null);
            }
        });
    }

    private void processRefund(Payment payment) {
        if (payment == null) {
            log.warn("Cannot process refund: payment is null");
            return;
        }
        
        // In a real application, this would integrate with a payment gateway
        // to process the refund asynchronously
        payment.setStatus("REFUND_PENDING");

        // Simulate refund processing
        try {
            // In a real app, this would call a payment service
            Thread.sleep(500);
            payment.setStatus("REFUNDED");
            payment.setRefundTime(LocalDateTime.now());
            log.info("Refund processed successfully for payment: {}", payment.getTransactionId());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            payment.setStatus("REFUND_FAILED");
            log.error("Refund processing was interrupted for payment: {}", payment.getTransactionId(), e);
        }
    }


    BookingDto mapToBookingDto(Booking booking, List<ShowSeat> seats) {
        if (booking == null) {
            throw new IllegalArgumentException("Booking cannot be null");
        }
        if (seats == null) {
            throw new IllegalArgumentException("Seats list cannot be null");
        }

        BookingDto.BookingDtoBuilder builder = BookingDto.builder()
                .id(booking.getId())
                .bookingNumber(booking.getBookingNumber())
                .bookingTime(booking.getBookingTime())
                .status(booking.getStatus())
                .totalAmount(booking.getTotalAmount())
                .cancellationTime(booking.getCancellationTime());

        // Map user details if available
        if (booking.getUser() != null) {
            UserDto userDto = UserDto.builder()
                    .id(booking.getUser().getId())
                    .name(booking.getUser().getName())
                    .email(booking.getUser().getEmail())
                    .phoneNumber(booking.getUser().getPhoneNumber())
                    .build();
            builder.user(userDto);
        }

        // Map show details if available
        if (booking.getShow() != null) {
            Show show = booking.getShow();
            ShowDto.ShowDtoBuilder showBuilder = ShowDto.builder()
                    .id(show.getId())
                    .startTime(show.getStartTime())
                    .endTime(show.getEndTime());

            // Map movie details if available
            if (show.getMovie() != null) {
                MovieDto movieDto = MovieDto.builder()
                        .id(show.getMovie().getId())
                        .title(show.getMovie().getTitle())
                        .durationMins(show.getMovie().getDurationMins())
                        .language(show.getMovie().getLanguage())
                        .build();
                showBuilder.movie(movieDto);
            }

            // Map screen and theater details if available
            if (show.getScreen() != null && show.getScreen().getTheater() != null) {
                TheaterDto theaterDto = TheaterDto.builder()
                        .id(show.getScreen().getTheater().getId())
                        .name(show.getScreen().getTheater().getName())
                        .city(show.getScreen().getTheater().getCity())
                        .totalScreens(show.getScreen().getTheater().getTotalScreen())
                        .build();

                ScreenDto screenDto = ScreenDto.builder()
                        .id(show.getScreen().getId())
                        .name(show.getScreen().getName())
                        .totalSeats(show.getScreen().getTotalSeat())
                        .theater(theaterDto)
                        .build();

                showBuilder.screen(screenDto);
            }

            builder.show(showBuilder.build());
        }

        // Map payment details if available
        if (booking.getPayment() != null) {
            Payment payment = booking.getPayment();
            PaymentDto paymentDto = PaymentDto.builder()
                    .id(payment.getId())
                    .amount(payment.getAmount())
                    .paymentTime(payment.getPaymentTime())
                    .paymentMethod(payment.getPaymentMethod())
                    .status(payment.getStatus())
                    .transactionId(payment.getTransactionId())
                    .build();
            builder.payment(paymentDto);
        }

        // Map seat details
        List<ShowSeatDto> showSeatDtos = seats.stream()
                .filter(Objects::nonNull)
                .map(showSeat -> {
                    if (showSeat.getSeat() == null) {
                        log.warn("ShowSeat with ID {} has no associated Seat", showSeat.getId());
                        return null;
                    }
                    SeatDto seatDto = SeatDto.builder()
                            .id(showSeat.getSeat().getId())
                            .seatNumber(showSeat.getSeat().getSeatNumber())
                            .seatType(showSeat.getSeat().getSeatType())
                            .price(showSeat.getSeat().getBasePrice())
                            .build();

                    return ShowSeatDto.builder()
                            .id(showSeat.getId())
                            .seat(seatDto)
                            .status(showSeat.getStatus())
                            .price(showSeat.getPrice())
                            .build();
                })
                .filter(Objects::nonNull)
                .collect(Collectors.toList());

        // Set seats and build the final DTO
        builder.seats(showSeatDtos);

        return builder.build();
    }

    @Transactional(readOnly = true)
    public List<BookingDto> getBookingsByDate(LocalDate date, org.springframework.data.domain.Pageable pageable) {
        if (date == null) {
            throw new IllegalArgumentException("Date cannot be null");
        }
        
        LocalDateTime startOfDay = date.atStartOfDay();
        LocalDateTime endOfDay = date.plusDays(1).atStartOfDay();
        
        List<Booking> bookings = bookingRepository.findByBookingTimeBetween(startOfDay, endOfDay);
        
        return bookings.stream()
                .map(booking -> {
                    List<ShowSeat> seats = showSeatRepository.findByBookingId(booking.getId());
                    return mapToBookingDto(booking, seats);
                })
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<BookingDto> getAllBookings(org.springframework.data.domain.Pageable pageable) {
        List<Booking> bookings = bookingRepository.findAll(pageable).getContent();
        
        return bookings.stream()
                .map(booking -> {
                    List<ShowSeat> seats = showSeatRepository.findByBookingId(booking.getId());
                    return mapToBookingDto(booking, seats);
                })
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public boolean areSeatsAvailable(Long showId, List<Long> seatIds) {
        if (showId == null || seatIds == null || seatIds.isEmpty()) {
            return false;
        }
        
        List<ShowSeat> seats = showSeatRepository.findByShowIdAndStatus(showId, SEAT_AVAILABLE);
        Set<Long> availableSeatIds = seats.stream()
                .map(seat -> seat.getSeat().getId())
                .collect(Collectors.toSet());
        
        return seatIds.stream().allMatch(availableSeatIds::contains);
    }
}
