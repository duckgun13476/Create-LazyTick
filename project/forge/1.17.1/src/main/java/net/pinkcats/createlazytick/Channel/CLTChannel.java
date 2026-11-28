package net.pinkcats.createlazytick.Channel;

import net.minecraftforge.fmllegacy.network.NetworkDirection;
import net.minecraftforge.fmllegacy.network.PacketDistributor;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.fmllegacy.network.NetworkRegistry;
import net.minecraftforge.fmllegacy.network.simple.SimpleChannel;

import static net.pinkcats.createlazytick.CreateLazyTick.DropResourceLocation;
import static net.pinkcats.createlazytick.CreateLazyTick.MODID;

public class CLTChannel {

    private static final String PROTOCOL_VERSION = "2";


    public static final SimpleChannel INSTANCE_TO_SERVER = NetworkRegistry.newSimpleChannel(
            DropResourceLocation(MODID,"dimension_to_server"),
            () -> PROTOCOL_VERSION,
            PROTOCOL_VERSION::equals,
            s -> true
    );
    public static void register_to_server() {
        INSTANCE_TO_SERVER.messageBuilder(ClockSyncPacket.class,1, NetworkDirection.PLAY_TO_SERVER)
                .decoder(ClockSyncPacket::new)
                .encoder(ClockSyncPacket::encode)
                .consumer(ClockSyncPacket::handle)
                .add();
        INSTANCE_TO_SERVER.messageBuilder(LazyTickStatePacket.class, 2, NetworkDirection.PLAY_TO_CLIENT)
                .decoder(LazyTickStatePacket::new)
                .encoder(LazyTickStatePacket::encode)
                .consumer(LazyTickStatePacket::handle)
                .add();
    }

    public static <MSG> void sendToServer(MSG message) {
        INSTANCE_TO_SERVER.sendToServer(message);
    }

    public static void sendToPlayer(LazyTickStatePacket message, ServerPlayer player) {
        INSTANCE_TO_SERVER.send(PacketDistributor.PLAYER.with(() -> player), message);
    }


}
