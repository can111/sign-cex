package com.xbank.cex.signatureservice.config;

import com.ibm.crypto.grep11.grpc.CryptoGrpc;
import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class Grep11Config {

    @Value("${GREP11_SERVER_ADDR}")
    private String grep11ServerAddr;

    @Bean(destroyMethod = "shutdown")
    public ManagedChannel managedChannel() {
        return ManagedChannelBuilder.forTarget(grep11ServerAddr)
                .usePlaintext() // Non-TLS for HPVS internal communication
                .build();
    }

    @Bean
    public CryptoGrpc.CryptoBlockingStub cryptoBlockingStub(ManagedChannel channel) {
        return CryptoGrpc.newBlockingStub(channel);
    }
}
