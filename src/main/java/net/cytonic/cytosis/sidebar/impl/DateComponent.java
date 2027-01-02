package net.cytonic.cytosis.sidebar.impl;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jspecify.annotations.NonNull;

import net.cytonic.cytosis.Cytosis;
import net.cytonic.cytosis.player.CytosisPlayer;
import net.cytonic.cytosis.sidebar.SidebarComponent;
import net.cytonic.cytosis.sidebar.SidebarViewer;
import net.cytonic.cytosis.utils.Msg;

public class DateComponent implements SidebarComponent<CytosisPlayer> {

    public static final SidebarComponent<CytosisPlayer> INSTANCE = new DateComponent();

    @Override
    public boolean canDisplay(@NotNull SidebarViewer<CytosisPlayer> viewer) {
        return true;
    }

    @Override
    public @Nullable Collection<Component> getContents(@NonNull CytosisPlayer player) {
        Component date = Msg.grey("%s/%s/%s <dark_grey>%s",
            LocalDate.now().getDayOfMonth(),
            LocalDate.now().getMonthValue(),
            String.valueOf(LocalDate.now().getYear()).substring(2),
            Cytosis.CONTEXT.SERVER_ID
        );
        return List.of(date);
    }

    @Override
    public int getComponentLength() {
        return 1;
    }

    @Override
    public @Nullable String getId() {
        return "DATE";
    }

    @Override
    public boolean isStatic() {
        return false;
    }
}
