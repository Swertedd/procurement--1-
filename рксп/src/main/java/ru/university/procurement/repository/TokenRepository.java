package ru.university.procurement.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import ru.university.procurement.model.Token;

public interface TokenRepository extends JpaRepository<Token, Long> {
}
