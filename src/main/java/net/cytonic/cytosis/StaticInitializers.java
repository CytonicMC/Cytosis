package net.cytonic.cytosis;

import java.util.List;

import net.minestom.server.Auth;
import net.minestom.server.MinecraftServer;
import net.minestom.server.instance.DynamicChunk;
import net.minestom.server.instance.InstanceContainer;
import net.minestom.server.instance.anvil.AnvilLoader;

import net.cytonic.cytosis.player.CytosisPlayer;

public class StaticInitializers {

    public static final MinecraftServer SERVER;

    static {
        // set some server flags
        System.setProperty("minestom.shutdown-on-signal", "false");
        System.setProperty("minestom.new-socket-write-lock", "true");
        System.setProperty("minestom.chunk-view-distance", "12");
        System.setProperty("event.multiple-parents", "true");


        // Initialize an offline placeholder for the native image. NativeMinestomService replaces
        // the process with the configured auth at runtime before the server starts.
        SERVER = MinecraftServer.init(new Auth.Offline());

        // forces initialization order
        var ignoredTheClasses = List.of(AnvilLoader.class, DynamicChunk.class, CytosisPlayer.class,
            InstanceContainer.class);
    }
}
