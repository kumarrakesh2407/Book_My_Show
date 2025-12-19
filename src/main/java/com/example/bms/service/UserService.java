package com.example.bms.service;

import com.example.bms.dto.UserDto;
import com.example.bms.exception.ResourceNotFoundException;
import com.example.bms.model.User;
import com.example.bms.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
public class UserService {

    @Autowired
    private UserRepository userRepository;

    @Transactional
    public UserDto createUser(UserDto userDto) {
        if (userDto == null) {
            throw new IllegalArgumentException("User data cannot be null");
        }
        
        // Validate required fields
        if (userDto.getName() == null || userDto.getName().trim().isEmpty()) {
            throw new IllegalArgumentException("User name is required");
        }
        
        if (userDto.getEmail() == null || userDto.getEmail().trim().isEmpty()) {
            throw new IllegalArgumentException("Email is required");
        }
        
        // Check if email already exists
        if (userRepository.existsByEmail(userDto.getEmail())) {
            throw new IllegalStateException("Email already exists: " + userDto.getEmail());
        }
        
        User user = mapToEntity(userDto);
        User savedUser = userRepository.save(user);
        return mapToDto(savedUser);
    }

    public UserDto getUserById(Long id) {
        if (id == null) {
            throw new IllegalArgumentException("User ID cannot be null");
        }
        
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + id));
        return mapToDto(user);
    }

    public List<UserDto>getAllUsers(){
        List<User> users = userRepository.findAll();
        return users.stream().map(this::mapToDto)
                .collect(Collectors.toList());
    }



    @Transactional
    public UserDto updateUser(Long id, UserDto userDto) {
        if (id == null) {
            throw new IllegalArgumentException("User ID cannot be null");
        }
        if (userDto == null) {
            throw new IllegalArgumentException("User data cannot be null");
        }
        
        User existingUser = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + id));
        
        // Update fields if they are not null in DTO
        if (userDto.getName() != null) {
            existingUser.setName(userDto.getName().trim());
        }
        
        if (userDto.getEmail() != null && !userDto.getEmail().equals(existingUser.getEmail())) {
            if (userRepository.existsByEmail(userDto.getEmail())) {
                throw new IllegalStateException("Email already in use: " + userDto.getEmail());
            }
            existingUser.setEmail(userDto.getEmail().trim());
        }
        
        if (userDto.getPhoneNumber() != null) {
            existingUser.setPhoneNumber(userDto.getPhoneNumber().trim());
        }
        
        User updatedUser = userRepository.save(existingUser);
        return mapToDto(updatedUser);
    }

    @Transactional
    public void deleteUser(Long id) {
        if (id == null) {
            throw new IllegalArgumentException("User ID cannot be null");
        }
        
        if (!userRepository.existsById(id)) {
            throw new ResourceNotFoundException("User not found with id: " + id);
        }
        
        userRepository.deleteById(id);
    }




    private User mapToEntity(UserDto userDto) {
        if (userDto == null) {
            return null;
        }
        
        User user = new User();
        user.setName(userDto.getName().trim());
        user.setEmail(userDto.getEmail().trim());
        
        if (userDto.getPhoneNumber() != null) {
            user.setPhoneNumber(userDto.getPhoneNumber().trim());
        }
        
        return user;
    }

    private UserDto mapToDto(User user) {
        if (user == null) {
            return null;
        }
        
        UserDto userDto = new UserDto();
        userDto.setId(user.getId());
        userDto.setName(user.getName());
        userDto.setEmail(user.getEmail());
        userDto.setPhoneNumber(user.getPhoneNumber());
        
        return userDto;
    }
}
