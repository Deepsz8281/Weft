package migration.fabric;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import java.util.function.IntConsumer;

final class MigrationClient {
    // measure: networking
    static void receive(IntConsumer report) {
        ClientPlayNetworking.registerGlobalReceiver(MigrationCommon.Pulse.TYPE, (pulse, context) -> report.accept(pulse.value()));
    }
    // end measure
}
