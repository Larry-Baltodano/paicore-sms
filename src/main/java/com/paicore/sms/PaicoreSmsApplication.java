package com.paicore.sms;

import com.paicore.sms.config.SmppProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.data.web.config.EnableSpringDataWebSupport;

import static org.springframework.data.web.config.EnableSpringDataWebSupport.PageSerializationMode.VIA_DTO;

@SpringBootApplication
@EnableSpringDataWebSupport(pageSerializationMode = VIA_DTO)
@EnableConfigurationProperties(SmppProperties.class)
public class PaicoreSmsApplication {

    public static void main(String[] args) {
        SpringApplication.run(PaicoreSmsApplication.class, args);
    }

}
