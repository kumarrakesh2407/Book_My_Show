package com.example.bms.controller;

import com.example.bms.dto.MovieDto;
import com.example.bms.service.MovieService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@Validated

@RestController
@RequestMapping("/api/movies")
public class MoviesController {

    private final MovieService movieService;

    @Autowired
    public MoviesController(MovieService movieService) {
        this.movieService = movieService;
    }

    @PostMapping
    public ResponseEntity<MovieDto> createMovie(
            @Valid @RequestBody MovieDto movieDto) {
        return new ResponseEntity<>(
            movieService.createMovie(movieDto), 
            HttpStatus.CREATED
        );
    }

    @GetMapping("/{id}")
    public ResponseEntity<MovieDto> getMovieById(
            @PathVariable @Min(1) Long id) {
        return ResponseEntity.ok(movieService.getMovieById(id));
    }

    @GetMapping
    public ResponseEntity<List<MovieDto>> getAllMovies(
            @RequestParam(required = false) String genre,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate releaseDate,
            @RequestParam(required = false) String language,
            @PageableDefault(size = 20) Pageable pageable) {
        
        if (genre != null) {
            return ResponseEntity.ok(movieService.getMoviesByGenre(genre));
        } else if (releaseDate != null) {
            return ResponseEntity.ok(movieService.getMoviesByReleaseDate(releaseDate));
        } else if (language != null) {
            return ResponseEntity.ok(movieService.getMoviesByLanguage(language));
        }
        
        Page<MovieDto> movies = movieService.getAllMovies(pageable);
        return ResponseEntity.ok(movies.getContent());
    }
    
    @GetMapping("/search")
    public ResponseEntity<List<MovieDto>> searchMovies(
            @RequestParam String query) {
        return ResponseEntity.ok(movieService.searchMovies(query));
    }
    
    @GetMapping("/now-showing")
    public ResponseEntity<List<MovieDto>> getNowShowing() {
        return ResponseEntity.ok(movieService.getNowShowing());
    }
    
    @GetMapping("/upcoming")
    public ResponseEntity<List<MovieDto>> getUpcomingMovies() {
        return ResponseEntity.ok(movieService.getUpcomingMovies());
    }
    
    @PutMapping("/{id}")
    public ResponseEntity<MovieDto> updateMovie(
            @PathVariable @Min(1) Long id,
            @Valid @RequestBody MovieDto movieDto) {
        return ResponseEntity.ok(movieService.updateMovie(id, movieDto));
    }
    
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteMovie(@PathVariable @Min(1) Long id) {
        movieService.deleteMovie(id);
    }
    
    @GetMapping("/{id}/shows")
    public ResponseEntity<?> getMovieShows(
            @PathVariable @Min(1) Long id,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        if (date != null) {
            return ResponseEntity.ok(movieService.getMovieShowsByDate(id, date));
        }
        return ResponseEntity.ok(movieService.getMovieShows(id));
    }
}
