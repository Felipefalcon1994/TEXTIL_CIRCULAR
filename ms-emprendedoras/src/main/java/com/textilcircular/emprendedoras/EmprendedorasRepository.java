package com.textilcircular.emprendedoras;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface EmprendedorasRepository extends JpaRepository<EmprendedorasModel, Long> {
}