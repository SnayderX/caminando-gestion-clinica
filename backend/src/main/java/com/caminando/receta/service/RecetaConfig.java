package com.caminando.receta.service;

import com.caminando.config.ClinicaProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/** Registra la identidad de la clinica que usa el membrete de las recetas. */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(ClinicaProperties.class)
public class RecetaConfig {}
