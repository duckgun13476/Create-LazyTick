package net.pinkcats.NutUI.menu.Connect;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import io.netty.handler.codec.DecoderException;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.pinkcats.NutUI.menu.NutKineticMenu;
import org.jetbrains.annotations.NotNull;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

public class MenuActionPacket implements CustomPacketPayload {
    private static final Gson GSON = new Gson();
    private static final int MAX_ACTION_LENGTH = 64;
    private static final int MAX_VARIABLES = 16;
    private static final int MAX_KEY_LENGTH = 64;
    private static final int MAX_VALUE_LENGTH = 256;

    private final String action;
    private final Map<String, String> variables;

    public static final Type<MenuActionPacket> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("createlazytick", "menu_action"));

    public static final StreamCodec<FriendlyByteBuf, MenuActionPacket> STREAM_CODEC = StreamCodec.ofMember(
            MenuActionPacket::encode,
            MenuActionPacket::new
    );

    public MenuActionPacket(String action, Map<String, ?> variables) {
        this.action = action == null ? "" : action;
        this.variables = encodeVariables(variables);
    }

    public MenuActionPacket(FriendlyByteBuf buf) {
        this.action = buf.readUtf(MAX_ACTION_LENGTH);
        int size = buf.readInt();
        if (size < 0 || size > MAX_VARIABLES) {
            throw new DecoderException("Invalid menu action field count: " + size);
        }
        Map<String, String> readVariables = new HashMap<>(size);
        for (int i = 0; i < size; i++) {
            readVariables.put(buf.readUtf(MAX_KEY_LENGTH), buf.readUtf(MAX_VALUE_LENGTH));
        }
        this.variables = readVariables;
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeUtf(action, MAX_ACTION_LENGTH);
        buf.writeInt(variables.size());
        for (Map.Entry<String, String> entry : variables.entrySet()) {
            buf.writeUtf(entry.getKey(), MAX_KEY_LENGTH);
            buf.writeUtf(entry.getValue(), MAX_VALUE_LENGTH);
        }
    }

    public void handle(IPayloadContext ctx) {
        if (ctx.flow().isServerbound()) {
            ctx.enqueueWork(() -> {
                if (!(ctx.player() instanceof ServerPlayer sender)) {
                    return;
                }
                if (!(sender.containerMenu instanceof NutKineticMenu.NutItemMenu menu) || !menu.stillValid(sender)) {
                    return;
                }
                if (!"clt_scroller_set".equals(action) && !"set_key".equals(action)) {
                    return;
                }

                Map<String, Object> decodedVariables;
                try {
                    decodedVariables = decodeVariables(variables);
                } catch (JsonParseException | NumberFormatException invalid) {
                    return;
                }
                if (decodedVariables == null) {
                    return;
                }
                if ("clt_scroller_set".equals(action)
                        && (!menu.getMenuId().equals(readMenuId(decodedVariables.get("menu_id")))
                        || !menu.getPos().equals(readBlockPos(decodedVariables)))) {
                    return;
                }

                menu.handleClientAction(sender, action, decodedVariables);
                Channel.syncMenuDataToPlayer(sender, Channel.currentDimensionId(sender), menu.buildAutoSyncVariables());
            });
        }
    }

    private static ResourceLocation readMenuId(Object value) {
        if (!(value instanceof String menuId) || menuId.isBlank()) {
            return null;
        }
        return ResourceLocation.tryParse(menuId);
    }

    private static BlockPos readBlockPos(Map<String, Object> variables) {
        Integer x = MenuActionFields.integer(variables.get("pos_x"));
        Integer y = MenuActionFields.integer(variables.get("pos_y"));
        Integer z = MenuActionFields.integer(variables.get("pos_z"));
        if (x == null || y == null || z == null) {
            return null;
        }
        return new BlockPos(x, y, z);
    }

    private static Map<String, String> encodeVariables(Map<String, ?> source) {
        if (source == null || source.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<String, String> out = new HashMap<>(source.size());
        for (Map.Entry<String, ?> entry : source.entrySet()) {
            Object value = entry.getValue();
            out.put(entry.getKey(), value == null ? "null" : GSON.toJson(value));
        }
        return out;
    }

    private static Map<String, Object> decodeVariables(Map<String, String> source) {
        if (source == null || source.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<String, Object> out = new HashMap<>(source.size());
        for (Map.Entry<String, String> entry : source.entrySet()) {
            JsonElement element = JsonParser.parseString(entry.getValue());
            if (!element.isJsonPrimitive()) {
                return null;
            }
            out.put(entry.getKey(), element.getAsJsonPrimitive().isNumber()
                    ? element.getAsBigDecimal() : GSON.fromJson(element, Object.class));
        }
        return out;
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
