package net.cytonic.cytosis.commands.staff.snooper;

import net.minestom.server.command.CommandManager;
import net.minestom.server.command.builder.arguments.ArgumentType;
import net.minestom.server.command.builder.arguments.minecraft.ArgumentResourceLocation;
import net.minestom.server.command.builder.suggestion.SuggestionEntry;

import net.cytonic.cytosis.Cytosis;
import net.cytonic.cytosis.commands.utils.CommandUtils;
import net.cytonic.cytosis.commands.utils.CytosisCommand;
import net.cytonic.cytosis.managers.SnooperManager;
import net.cytonic.cytosis.player.CytosisPlayer;

public class SnooperCommand extends CytosisCommand {

    public static final ArgumentResourceLocation CHANNELS = ArgumentType.ResourceLocation("channels");

    static {
        CHANNELS.setSuggestionCallback((commandSender, ctx, suggestion) -> {
            if (!(commandSender instanceof CytosisPlayer player)) return;
            CommandUtils.filterEntries(ctx.get(CHANNELS) == null ? "" : ctx.get(CHANNELS).asMinimalString(),
                Cytosis.get(SnooperManager.class).getAllChannels(player)
                    .stream().map(SuggestionEntry::new)
                    .toList()).forEach(suggestion::addEntry);
        });
    }

    public SnooperCommand() {
        super("snooper");
        setCondition(CommandUtils.IS_STAFF);
        setDefaultExecutor(
            (sender, _) -> Cytosis.get(CommandManager.class).execute(sender, "snooper help"));
    }
}