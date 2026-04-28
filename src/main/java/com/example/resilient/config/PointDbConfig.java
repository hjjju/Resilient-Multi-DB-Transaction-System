package com.example.resilient.config;

import com.zaxxer.hikari.HikariDataSource;
import jakarta.persistence.EntityManagerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.orm.jpa.EntityManagerFactoryBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.transaction.PlatformTransactionManager;

import javax.sql.DataSource;

@Configuration
@EnableJpaRepositories(
        basePackages = "com.example.resilient.point.repository",
        entityManagerFactoryRef = "pointEntityManagerFactory",
        transactionManagerRef = "pointTransactionManager"
)
public class PointDbConfig {

    @Bean
    @ConfigurationProperties(prefix = "app.datasource.point")
    public DataSource pointDataSource() {
        return new HikariDataSource();
    }

    @Bean
    public LocalContainerEntityManagerFactoryBean pointEntityManagerFactory(
            EntityManagerFactoryBuilder builder,
            @Qualifier("pointDataSource") DataSource dataSource
    ) {
        return builder
                .dataSource(dataSource)
                .packages("com.example.resilient.point.entity")
                .persistenceUnit("point")
                .build();
    }

    @Bean
    public PlatformTransactionManager pointTransactionManager(
            @Qualifier("pointEntityManagerFactory") EntityManagerFactory entityManagerFactory
    ) {
        return new JpaTransactionManager(entityManagerFactory);
    }
}
