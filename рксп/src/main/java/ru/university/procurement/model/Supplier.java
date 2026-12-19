package ru.university.procurement.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "suppliers")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Supplier {
    /** Рейтинг нового поставщика, у которого ещё не было поставок */
    public static final double DEFAULT_RELIABILITY_SCORE = 3.0;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String name;

    private String contactInfo;

    // 0..5, пересчитывается по факту поставок
    @Column(nullable = false)
    @Builder.Default
    private double reliabilityScore = DEFAULT_RELIABILITY_SCORE;
}
