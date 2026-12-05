package migration.weft;

import dev.weft.api.networking.ClientPlayNetworking;

import java.util.function.IntConsumer;

final class MigrationClient {
    // measure: networking
    static void receive(IntConsumer report) {
        ClientPlayNetworking.receive(MigrationCommon.pulse, (pulse, client) -> report.accept(pulse.value()));
    }
    // end measure
}
