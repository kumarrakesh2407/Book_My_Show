package com.example.bms.service;

import com.example.bms.dto.*;
import com.example.bms.exception.ResourceNotFoundException;
import com.example.bms.model.*;
import com.example.bms.repository.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
public class ShowService {

    @Autowired
    private MovieRepository movieRepository;

    @Autowired
    private ScreenRepository screenRepository;

    @Autowired
    private ShowRepository showRepository;

    @Autowired
    private ShowSeatRepository showSeatRepository;

    @Transactional
    public ShowDto createShow(ShowDto showDto) {
        if (showDto == null || showDto.getMovie() == null || showDto.getScreen() == null) {
            throw new IllegalArgumentException("Show details, movie, and screen must be provided");
        }
        
        if (showDto.getStartTime() == null || showDto.getEndTime() == null) {
            throw new IllegalArgumentException("Start time and end time are required");
        }
        
        if (showDto.getEndTime().isBefore(showDto.getStartTime())) {
            throw new IllegalArgumentException("End time must be after start time");
        }

        Show show = new Show();
        Movie movie = movieRepository.findById(showDto.getMovie().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Movie not found with id: " + showDto.getMovie().getId()));

        Screen screen = screenRepository.findById(showDto.getScreen().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Screen not found with id: " + showDto.getScreen().getId()));

        show.setMovie(movie);
        show.setScreen(screen);
        show.setStartTime(showDto.getStartTime());
        show.setEndTime(showDto.getEndTime());
        
        Show savedShow = showRepository.save(show);
        List<ShowSeat> availableSeats = showSeatRepository.findByShowIdAndStatus(savedShow.getId(), "AVAILABLE");
        return mapToDto(savedShow, availableSeats);

    }


    public ShowDto getShowById(Long id) {
        if (id == null) {
            throw new IllegalArgumentException("Show ID cannot be null");
        }
        
        Show show = showRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Show not found with id: " + id));
                
        List<ShowSeat> availableSeats = showSeatRepository.findByShowIdAndStatus(show.getId(), "AVAILABLE");
        return mapToDto(show, availableSeats);
    }

    public List<ShowDto> getAllShows() {
        List<Show> shows = showRepository.findAll();
        return shows.stream()
            .map(show -> {
                List<ShowSeat> availableSeats = showSeatRepository.findByShowIdAndStatus(show.getId(), "AVAILABLE");
                return mapToDto(show, availableSeats);
            })
            .collect(Collectors.toList());
    }


    public List<ShowDto> getAllShowsByMovie(Long movieId) {
        List<Show> shows = showRepository.findByMovieId(movieId);
        return shows.stream()
            .map(show -> {
                List<ShowSeat> availableSeats = showSeatRepository.findByShowIdAndStatus(show.getId(), "AVAILABLE");
                return mapToDto(show, availableSeats);
            })
            .collect(Collectors.toList());
    }


    public List<ShowDto> getShowsByMovieAndCity(Long movieId, String city) {
        List<Show> shows = showRepository.findByMovie_IdAndScreen_Theater_City(movieId, city);
        return shows.stream()
            .map(show -> {
                List<ShowSeat> availableSeats = showSeatRepository.findByShowIdAndStatus(show.getId(), "AVAILABLE");
                return mapToDto(show, availableSeats);
            })
            .collect(Collectors.toList());
    }


    public List<ShowDto> getShowsByDateRange(LocalDateTime startDate, LocalDateTime endDate) {
        List<Show> shows = showRepository.findByStartTimeBetween(startDate, endDate);
        return shows.stream()
            .map(show -> {
                List<ShowSeat> availableSeats = showSeatRepository.findByShowIdAndStatus(show.getId(), "AVAILABLE");
                return mapToDto(show, availableSeats);
            })
            .collect(Collectors.toList());
    }


    private ShowDto mapToDto(Show show, List<ShowSeat> availableSeats) {
        if (show == null) {
            return null;
        }
        
        ShowDto showDto = new ShowDto();
        showDto.setId(show.getId());
        showDto.setStartTime(show.getStartTime());
        showDto.setEndTime(show.getEndTime());
        
        if (show.getMovie() == null || show.getScreen() == null) {
            throw new IllegalStateException("Show must have both movie and screen information");
        }

        showDto.setMovie(new MovieDto(
                show.getMovie().getId(),
                show.getMovie().getTitle(),
                show.getMovie().getDescription(),
                show.getMovie().getLanguage(),
                show.getMovie().getGenre(),
                show.getMovie().getDurationMins(),
                show.getMovie().getReleaseDate(),
                show.getMovie().getPosterUrl()
        ));

        TheaterDto theaterDto = new TheaterDto(
                show.getScreen().getTheater().getId(),
                show.getScreen().getTheater().getName(),
                show.getScreen().getTheater().getAddress(),
                show.getScreen().getTheater().getCity(),
                show.getScreen().getTheater().getTotalScreen()
        );

        showDto.setScreen(new ScreenDto(
                show.getScreen().getId(),
                show.getScreen().getName(),
                show.getScreen().getTotalSeat(),
                theaterDto
        ));

       List<ShowSeatDto> seatDtos = availableSeats.stream()
                .map(seat -> {
                    ShowSeatDto showSeatDto = new ShowSeatDto();
                    showSeatDto.setId(seat.getId());
                    showSeatDto.setStatus(seat.getStatus());
                    showSeatDto.setPrice(seat.getPrice());

                    SeatDto baseSeatDto = new SeatDto();
                    baseSeatDto.setId(seat.getSeat().getId());
                    baseSeatDto.setSeatNumber(seat.getSeat().getSeatNumber());
                    baseSeatDto.setSeatType(seat.getSeat().getSeatType());
                    baseSeatDto.setPrice(seat.getSeat().getBasePrice());
                    showSeatDto.setSeat(baseSeatDto);
                    return showSeatDto;
                })
                .collect(Collectors.toList());


       showDto.setAvailableSeats(seatDtos);
       return showDto;
    }
}
