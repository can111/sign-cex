package com.xbank.cex.signatureservice.health;

import com.ibm.crypto.grep11.grpc.CryptoGrpc;
import com.ibm.crypto.grep11.grpc.GetMechanismInfoRequest;
import io.grpc.ConnectivityState;
import io.grpc.ManagedChannel;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.stereotype.Component;

@Component
public class Grep11HealthIndicator implements HealthIndicator {

    // CKM_SHA256 constant
    private static final long CKM_SHA256 = 0x00000250L;

    @Autowired
    private CryptoGrpc.CryptoBlockingStub cryptoStub;

    @Autowired
    private ManagedChannel managedChannel;

    @Override
    public Health health() {
        // Quick check: channel state
        ConnectivityState state = managedChannel.getState(true);

        if (state == ConnectivityState.TRANSIENT_FAILURE || state == ConnectivityState.SHUTDOWN) {
            return Health.down()
                    .withDetail("gRPC Connectivity State", state.name())
                    .build();
        }

        try {
            // Functional check: Query Mechanism Info for SHA256
            // This ensures the server is actually reachable and responding to standard
            // PKCS11 queries.
            cryptoStub.getMechanismInfo(GetMechanismInfoRequest.newBuilder()
                    .setMech(CKM_SHA256)
                    .build());

            return Health.up()
                    .withDetail("gRPC Connectivity State", state.name())
                    .withDetail("Backend", "IBM HPVS Grep11")
                    .build();
        } catch (Exception e) {
            return Health.down(e)
                    .withDetail("gRPC Connectivity State", state.name())
                    .build();
        }
    }
}
