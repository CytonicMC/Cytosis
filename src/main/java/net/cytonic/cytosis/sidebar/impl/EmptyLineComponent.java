package net.cytonic.cytosis.sidebar.impl;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jspecify.annotations.NonNull;

import net.cytonic.cytosis.player.CytosisPlayer;
import net.cytonic.cytosis.sidebar.SidebarComponent;
import net.cytonic.cytosis.sidebar.SidebarViewer;

/**
 * A "throwaway" component which holds a blank line in the sidebar. It intentionally doesn't have a static reference, as
 * it is not intended to be updated.
 */
public class EmptyLineComponent implements SidebarComponent<CytosisPlayer> {

    private final UUID uuid = UUID.randomUUID();

    @Override
    public boolean canDisplay(@NotNull SidebarViewer<CytosisPlayer> viewer) {
        return true;
    }

    @Override
    public @Nullable Collection<Component> getContents(@NonNull CytosisPlayer player) {
        return List.of(Component.empty());
    }

    @Override
    public int getComponentLength() {
        return 1;
    }

    @Override
    public @Nullable String getId() {
        return "EMPTY_" + uuid;
    }

    @Override
    public boolean isStatic() {
        return true;
    }
}
