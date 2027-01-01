package net.cytonic.cytosis.playerlist;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration.State;
import net.minestom.server.entity.PlayerSkin;
import net.minestom.server.network.packet.server.play.PlayerInfoUpdatePacket;
import org.jetbrains.annotations.Nullable;

import net.cytonic.cytosis.Cytosis;
import net.cytonic.cytosis.data.enums.PlayerRank;
import net.cytonic.cytosis.player.CytosisPlayer;
import net.cytonic.cytosis.utils.Msg;

import static net.kyori.adventure.text.format.TextDecoration.ITALIC;
import static net.kyori.adventure.text.format.TextDecoration.STRIKETHROUGH;

/**
 * A creator for the playerlist, for use with {@link net.cytonic.cytosis.managers.PlayerListManager}
 */
public interface PlayerlistCreator<P extends CytosisPlayer> {

    Function<CytosisPlayer, Column> PLAYER_COLUMN = (player) -> {
        List<PlayerListEntry> players = new ArrayList<>();
        for (CytosisPlayer p : Cytosis.getOnlinePlayers()) {
            if (p.isVanished()) {
                if (!player.isStaff()) {
                    continue;
                }
                Component nicked = p.isNicked() ? Msg.darkAqua(" \uD83C\uDFAD") : Component.empty();
                nicked = nicked.decoration(STRIKETHROUGH, State.FALSE).decoration(ITALIC, State.FALSE);
                players.add(new PlayerListEntry(
                    p.getRank().getPrefix().color(NamedTextColor.GRAY).decorate(STRIKETHROUGH, ITALIC)
                        .append(p.getTrueName().color(NamedTextColor.GRAY).decorate(STRIKETHROUGH, ITALIC))
                        .append(nicked),
                    p.getRank().ordinal(), favicon(p.getTrueSkin())));
                continue;
            }
            if (p.isNicked()) {
                PlayerRank rank = p.getTrueRank();
                if (player.getUuid().equals(p.getUuid())) {
                    players.add(new PlayerListEntry(rank.getPrefix()
                        .append(p.getTrueName().color(rank.getTeamColor().textColor())), rank.ordinal(),
                        favicon(p.getTrueSkin())));
                    continue;
                }

                if (player.isStaff()) {
                    players.add(new PlayerListEntry(
                        rank.getPrefix().append(p.getTrueName().color(rank.getTeamColor().textColor()))
                            .append(Msg.darkAqua(" \uD83C\uDFAD")), p.getRank()
                        .ordinal(), favicon(p.getTrueSkin())));
                    continue;
                }
            }
            PlayerRank rank = p.getRank();
            players.add(new PlayerListEntry(p.formattedName(), rank.ordinal(),
                favicon(p.getSkin())));
        }

        Column playerCol = new Column(Msg.mm("<dark_purple><b>        Players    "), PlayerListFavicon.PURPLE);
        if (players.size() > 19) {
            int extra = players.size() - 18;
            players = new ArrayList<>(players.subList(0, 18));
            players.add(new PlayerListEntry(Msg.mm("<italic> + %d more", extra), 100));
        }
        playerCol.setEntries(players);
        return playerCol;
    };

    private static PlayerInfoUpdatePacket.Property favicon(@Nullable PlayerSkin skin) {
        if (skin == null) return PlayerListFavicon.GREY.getProperty();
        return new PlayerInfoUpdatePacket.Property("textures", skin.textures(), skin.signature());
    }

    /**
     * Creates all the categories for the playerlist
     *
     * @param player The player to create {@link Column}s for
     * @return The list of categories
     */
    List<Column> createColumns(P player);

    /**
     * Creates the header for the playerlist
     *
     * @param player The player to create the header for
     * @return The header in Component form
     */
    Component header(P player);

    /**
     * creates the footer for the playerlist
     *
     * @param player The player to create the footer for
     * @return The footer in Component form
     */
    Component footer(P player);

    /**
     * Gets the number of columns, between one and 4, inclusive.
     *
     * @return A number between 1 and 4  [1, 4]
     */
    int getColumnCount();
}
