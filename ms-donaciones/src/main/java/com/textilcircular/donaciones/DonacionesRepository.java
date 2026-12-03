package com.textilcircular.donaciones;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface DonacionesRepository extends JpaRepository<DonacionesModel, Long> {
}