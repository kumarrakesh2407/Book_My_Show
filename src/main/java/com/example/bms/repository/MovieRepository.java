package com.example.bms.repository;

import com.example.bms.model.Booking;
import com.example.bms.model.Movie;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface MovieRepository extends JpaRepository<Movie,Long>
{
    List<Movie> findByLanguage(String language);

    List<Movie> findByGenre(String genre);

    List<Movie> findByTitleContaining(String title);

    boolean existsByTitleIgnoreCase(String title);

    List<Movie> findByTitleContainingIgnoreCaseOrDescriptionContainingIgnoreCase(String title, String description);

    List<Movie> findByGenreIgnoreCase(String genre);

    List<Movie> findByReleaseDateLessThanEqual(LocalDate releaseDate);

    List<Movie> findByReleaseDateAfter(LocalDate releaseDate);

    List<Movie> findByReleaseDate(LocalDate releaseDate);

    @Query("SELECT COUNT(s) > 0 FROM Show s WHERE s.movie.id = ?1 AND s.startTime > CURRENT_TIMESTAMP")
    boolean hasActiveShows(Long movieId);
}
