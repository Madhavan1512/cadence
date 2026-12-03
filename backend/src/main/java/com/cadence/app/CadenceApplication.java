package com.cadence.app;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.context.annotation.Bean;
import org.springframework.web.client.RestClient;
@SpringBootApplication @EnableScheduling
public class CadenceApplication {
    public static void main(String[] args){SpringApplication.run(CadenceApplication.class,args);}

    @Bean RestClient.Builder restClientBuilder(){return RestClient.builder();}
}
