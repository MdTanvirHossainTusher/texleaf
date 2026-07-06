package com.tesseract.texleaf.repository;

import com.tesseract.texleaf.model.entity.Project;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProjectRepository extends JpaRepository<Project, Long> {
}
