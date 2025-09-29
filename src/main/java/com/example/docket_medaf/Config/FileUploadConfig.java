package com.example.docket_medaf.Config;

import org.springframework.boot.web.servlet.MultipartConfigFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.unit.DataSize;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import jakarta.servlet.MultipartConfigElement;

@Configuration
public class FileUploadConfig implements WebMvcConfigurer {

    /**
     * Configuration pour les uploads de fichiers Excel
     */
    @Bean
    public MultipartConfigElement multipartConfigElement() {
        MultipartConfigFactory factory = new MultipartConfigFactory();

        // Taille max du fichier : 50MB
        factory.setMaxFileSize(DataSize.ofMegabytes(50));

        // Taille max de la requête : 50MB
        factory.setMaxRequestSize(DataSize.ofMegabytes(50));

        // Seuil pour écrire sur disque : 10KB
        factory.setFileSizeThreshold(DataSize.ofKilobytes(10));

        return factory.createMultipartConfig();
    }

}