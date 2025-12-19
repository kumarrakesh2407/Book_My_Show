package com.example.bms.repository;

import com.example.bms.model.Movie;
import com.example.bms.model.Theater;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface TheaterRepository extends JpaRepository<Theater,Long>
{
    List<Theater>findByCity(String city);


}
