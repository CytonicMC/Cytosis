package net.cytonic.cytosis.commands.staff.snooper;

import net.kyori.adventure.key.Key;

import net.cytonic.cytosis.Cytosis;
import net.cytonic.cytosis.commands.utils.CommandUtils;
import net.cytonic.cytosis.commands.utils.CytosisCommand;
import net.cytonic.cytosis.commands.utils.SubCommand;
import net.cytonic.cytosis.managers.SnooperManager;
import net.cytonic.cytosis.player.CytosisPlayer;
import net.cytonic.cytosis.utils.Msg;

@SubCommand(SnooperCommand.class)
class BlindCommand extends CytosisCommand {

    BlindCommand() {
        super("blind");
        setCondition(CommandUtils.IS_STAFF);
        setDefaultExecutor((s, ignored) -> s.sendMessage(Msg.whoops("You need to specify a channel!")));

        addSyntax((sender, context) -> {
            if (!(sender instanceof CytosisPlayer player)) return;
            Key rawChannel = context.get(SnooperCommand.CHANNELS);
            SnooperManager snooperManager = Cytosis.get(SnooperManager.class);
            if (!snooperManager.getAllChannels(player).contains(rawChannel.asString())) {
                player.whoops(
                    "The channel '%s' either doesn't exist, or you don't have access to it.", rawChannel);
                return;
            }
            snooperManager.blind(player, rawChannel.asString());
        }, SnooperCommand.CHANNELS);
    }
}