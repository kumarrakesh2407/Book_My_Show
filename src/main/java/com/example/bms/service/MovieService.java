package com.example.bms.service;

import com.example.bms.dto.MovieDto;
import com.example.bms.exception.ResourceNotFoundException;
import com.example.bms.model.Movie;
import com.example.bms.repository.MovieRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
public class MovieService {

    private final MovieRepository movieRepository;

    private ShowService showService;

    @Autowired
    public MovieService(MovieRepository movieRepository, ShowService showService) {
        this.movieRepository = movieRepository;
        this.showService = showService;
    }

    @Transactional
    public MovieDto createMovie(MovieDto movieDto) {
        if (movieDto == null) {
            throw new IllegalArgumentException("Movie data cannot be null");
        }
        
        validateMovieData(movieDto);
        
        if (movieRepository.existsByTitleIgnoreCase(movieDto.getTitle())) {
            throw new IllegalStateException("Movie with title " + movieDto.getTitle() + " already exists");
        }
        
        Movie movie = mapToEntity(movieDto);
        Movie savedMovie = movieRepository.save(movie);
        return mapToDto(savedMovie);
    }


    private MovieDto mapToDto(Movie movie) {
        if (movie == null) {
            return null;
        }
        
        return MovieDto.builder()
                .id(movie.getId())
                .title(movie.getTitle())
                .description(movie.getDescription())
                .language(movie.getLanguage())
                .genre(movie.getGenre())
                .durationMins(movie.getDurationMins())
                .releaseDate(movie.getReleaseDate())
                .posterUrl(movie.getPosterUrl())
                .build();
    }


    public MovieDto getMovieById(Long id) {
        if (id == null) {
            throw new IllegalArgumentException("Movie ID cannot be null");
        }
        
        Movie movie = movieRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Movie not found with id: " + id));
        return mapToDto(movie);
    }


    public List<MovieDto> getAllMovies() {
        return movieRepository.findAll().stream()
                .map(this::mapToDto)
                .collect(Collectors.toList());
    }
    
    public Page<MovieDto> getAllMovies(Pageable pageable) {
        return movieRepository.findAll(pageable)
                .map(this::mapToDto);
    }

    public List<MovieDto> searchMovies(String query) {
        if (query == null || query.trim().isEmpty()) {
            throw new IllegalArgumentException("Search query cannot be empty");
        }
        
        return movieRepository.findByTitleContainingIgnoreCaseOrDescriptionContainingIgnoreCase(query, query)
                .stream()
                .map(this::mapToDto)
                .collect(Collectors.toList());
    }


    @Transactional
    public MovieDto updateMovie(Long id, MovieDto movieDto) {
        if (id == null) {
            throw new IllegalArgumentException("Movie ID cannot be null");
        }
        if (movieDto == null) {
            throw new IllegalArgumentException("Movie data cannot be null");
        }
        
        validateMovieData(movieDto);
        
        Movie existingMovie = movieRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Movie not found with id: " + id));
                
        // Check if title is being changed and if the new title already exists
        if (!existingMovie.getTitle().equalsIgnoreCase(movieDto.getTitle()) && 
            movieRepository.existsByTitleIgnoreCase(movieDto.getTitle())) {
            throw new IllegalStateException("Movie with title " + movieDto.getTitle() + " already exists");
        }
        
        // Update fields
        existingMovie.setTitle(movieDto.getTitle());
        existingMovie.setDescription(movieDto.getDescription());
        existingMovie.setLanguage(movieDto.getLanguage());
        existingMovie.setDurationMins(movieDto.getDurationMins());
        existingMovie.setGenre(movieDto.getGenre());
        existingMovie.setReleaseDate(movieDto.getReleaseDate());
        existingMovie.setPosterUrl(movieDto.getPosterUrl());

        Movie updatedMovie = movieRepository.save(existingMovie);
        return mapToDto(updatedMovie);
    }


    @Transactional
    public void deleteMovie(Long id) {
        if (id == null) {
            throw new IllegalArgumentException("Movie ID cannot be null");
        }
        
        if (!movieRepository.existsById(id)) {
            throw new ResourceNotFoundException("Movie not found with id: " + id);
        }
        
        // Check if there are any shows associated with this movie
        if (movieRepository.hasActiveShows(id)) {
            throw new IllegalStateException("Cannot delete movie with active shows");
        }
        
        movieRepository.deleteById(id);
    }



    public List<MovieDto> getMoviesByGenre(String genre) {
        if (genre == null || genre.trim().isEmpty()) {
            throw new IllegalArgumentException("Genre cannot be empty");
        }
        
        return movieRepository.findByGenreIgnoreCase(genre)
                .stream()
                .map(this::mapToDto)
                .collect(Collectors.toList());
    }
    
    public List<MovieDto> getNowShowing() {
        return movieRepository.findByReleaseDateLessThanEqual(LocalDate.now())
                .stream()
                .map(this::mapToDto)
                .collect(Collectors.toList());
    }
    
    public List<MovieDto> getUpcomingMovies() {
        return movieRepository.findByReleaseDateAfter(LocalDate.now())
                .stream()
                .map(this::mapToDto)
                .collect(Collectors.toList());
    }

    public List<MovieDto> getMoviesByReleaseDate(LocalDate date) {
        if (date == null) {
            throw new IllegalArgumentException("Release date cannot be null");
        }
        return movieRepository.findByReleaseDate(date)
                .stream()
                .map(this::mapToDto)
                .collect(Collectors.toList());
    }

    public List<MovieDto> getMoviesByLanguage(String language) {
        if (language == null || language.trim().isEmpty()) {
            throw new IllegalArgumentException("Language cannot be empty");
        }
        return movieRepository.findByLanguage(language)
                .stream()
                .map(this::mapToDto)
                .collect(Collectors.toList());
    }

    public List<com.example.bms.dto.ShowDto> getMovieShows(Long movieId) {
        return showService.getAllShowsByMovie(movieId);
    }

    public List<com.example.bms.dto.ShowDto> getMovieShowsByDate(Long movieId, LocalDate date) {
        if (date == null) {
            throw new IllegalArgumentException("Date cannot be null");
        }
        return showService.getAllShowsByMovie(movieId).stream()
                .filter(showDto -> showDto.getStartTime() != null && showDto.getStartTime().toLocalDate().equals(date))
                .collect(Collectors.toList());
    }


    private Movie mapToEntity(MovieDto movieDto) {
        if (movieDto == null) {
            return null;
        }
        
        return Movie.builder()
                .title(movieDto.getTitle())
                .description(movieDto.getDescription())
                .language(movieDto.getLanguage())
                .durationMins(movieDto.getDurationMins())
                .genre(movieDto.getGenre())
                .releaseDate(movieDto.getReleaseDate())
                .posterUrl(movieDto.getPosterUrl())
                .build();
    }
    
    private void validateMovieData(MovieDto movieDto) {
        if (movieDto.getTitle() == null || movieDto.getTitle().trim().isEmpty()) {
            throw new IllegalArgumentException("Movie title is required");
        }
        if (movieDto.getDurationMins() <= 0) {
            throw new IllegalArgumentException("Movie duration must be greater than 0");
        }
        if (movieDto.getReleaseDate() == null) {
            throw new IllegalArgumentException("Release date is required");
        }
    }
}
