package com.akashiic.netherbench;

import java.util.UUID;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.Packet;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.management.ItemInWorldManager;
import net.minecraft.util.DamageSource;
import net.minecraft.world.WorldServer;

import com.mojang.authlib.GameProfile;

import io.netty.channel.embedded.EmbeddedChannel;

/**
 * A player without a client: loads chunks, is tracked and hunted like any other, and its packets are built and then
 * dropped, so compression and the network are not measured.
 */
final class BenchPlayer extends EntityPlayerMP {

    BenchPlayer(MinecraftServer server, WorldServer world, int number, double x, double y, double z) {
        super(
            server,
            world,
            new GameProfile(new UUID(0x4e42L, number), "Bench" + number),
            new ItemInWorldManager(world));
        NetworkManager network = new NetworkManager(false);
        new EmbeddedChannel(network); // gives the manager an open channel
        new NetHandlerPlayServer(server, network, this) {

            @Override
            public void sendPacket(Packet packet) {}
        };
        this.setPosition(x, y, z);
    }

    /** Joins the way a login does, without the packets and messages of one. */
    void join() {
        WorldServer world = this.getServerForPlayer();
        this.mcServer.getConfigurationManager().playerEntityList.add(this);
        world.spawnEntityInWorld(this);
        world.getPlayerManager()
            .addPlayer(this);
    }

    void moveTo(double x, double y, double z) {
        this.setPosition(x, y, z);
        this.mcServer.getConfigurationManager()
            .updatePlayerPertinentChunks(this);
    }

    /** Still a target for mobs, which the "invulnerable" ability would not be. */
    @Override
    public boolean attackEntityFrom(DamageSource source, float amount) {
        return false;
    }
}
