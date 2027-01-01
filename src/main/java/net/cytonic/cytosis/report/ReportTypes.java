package net.cytonic.cytosis.report;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import net.kyori.adventure.inventory.Book;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.minestom.server.codec.Codec;
import net.minestom.server.codec.StructCodec;
import org.bson.conversions.Bson;
import org.jetbrains.annotations.NotNull;

import net.cytonic.cytosis.Cytosis;
import net.cytonic.cytosis.data.MongoDatabase;
import net.cytonic.cytosis.data.enums.ChatChannel;
import net.cytonic.cytosis.data.objects.ChatMessage;
import net.cytonic.cytosis.logging.Logger;
import net.cytonic.cytosis.parties.PartyManager;
import net.cytonic.cytosis.utils.Msg;
import net.cytonic.cytosis.utils.Utils;
import net.cytonic.protocol.data.objects.Party;

import static com.mongodb.client.model.Filters.and;
import static com.mongodb.client.model.Filters.eq;
import static com.mongodb.client.model.Filters.gte;
import static com.mongodb.client.model.Filters.lt;

interface ReportTypes {

    ReportType<ChatReport> CHAT = new ChatReport();

    static List<ReportType<?>> builtIn() {
        return Utils.list(CHAT);
    }

    record ChatReport() implements ReportType<ChatReport> {

        @Override
        public @NotNull Key getKey() {
            return Key.key("cytosis:chat_report");
        }

        @Override
        public @NotNull Codec<? extends ReportContext<ChatReport>> getContextCodec() {
            return StructCodec.struct(
                "messages", ChatMessage.CODEC.list(), ChatReportContext::getMessages,
                "channel", Codec.Enum(ChatChannel.class), ChatReportContext::getChannel,
                ChatReportContext::new
            );
        }

        @Override
        public @NotNull Component getDisplayName() {
            return Msg.mm("Chat Message(s)");
        }

        @Override
        public @NotNull Book getCustomizerBook(String user, UUID target) {
            Component page = Msg.mm("""
                    Where did you see %s's messages in?
                    
                    """, user)
                .append(Msg.black("<b>»</b> Public Chat").clickEvent(Msg.callback(p ->
                    getSummaryBook(user, p.getUuid(), target, ChatChannel.ALL)
                        .exceptionally(t -> {
                            p.closeBook();
                            if (t.getCause() instanceof NoContextException) {
                                p.sendMessage(
                                    Msg.whoops(user + " has not sent any messages in the Public channel recently."));
                                return null;
                            }
                            Logger.error("An error occurred whilst reporting a public chat message: ", t.getCause());
                            p.whoops("An unknown error occurred whilst reporting " + user + ".");
                            return null;
                        }).thenAccept(book -> {
                            if (book != null) p.openBook(book);
                        })))).appendNewline()
                .append(Msg.black("<b>»</b> Party Chat").clickEvent(Msg.callback(p -> {
                    getSummaryBook(user, p.getUuid(), target, ChatChannel.PARTY)
                        .exceptionally(t -> {
                            p.closeBook();
                            if (t.getCause() instanceof NoContextException) {
                                p.whoops(user + " has not sent any messages in the Party channel recently.");
                                return null;
                            }

                            Logger.error("An error occurred whilst reporting a party chat message: ", t.getCause());
                            p.whoops("An unknown error occurred whilst reporting %s.", user);
                            return null;
                        }).thenAccept(book -> {
                            if (book != null) p.openBook(book);
                        });
                }))).appendNewline()
                .append(Msg.black("<b>»</b> Private Message").clickEvent(Msg.callback(p -> {
                    getSummaryBook(user, p.getUuid(), target, ChatChannel.PRIVATE_MESSAGE)
                        .exceptionally(t -> {
                            p.closeBook();
                            if (t.getCause() instanceof NoContextException) {
                                p.whoops("%s has not sent you any messages in a Private channel recently.", user);
                                return null;
                            }

                            Logger.error("An error occurred whilst reporting a private message: ", t.getCause());
                            p.whoops("An unknown error occurred whilst reporting %s.", user);
                            return null;
                        }).thenAccept(book -> {
                            if (book != null) p.openBook(book);
                        });
                }))).appendNewline().appendNewline().appendNewline()
                .append(Msg.red("<b>[CANCEL]</b>").clickEvent(ClickEvent.runCommand("dummy")));

            return Book.builder()
                .author(Msg.aqua("CytonicMC"))
                .addPage(page)
                .title(Msg.white("Chat Report Channel"))
                .build();
        }

        private @NotNull CompletableFuture<Book> getSummaryBook(String user, UUID sender, UUID target,
            ChatChannel channel) {
            return CompletableFuture.supplyAsync(() -> {
                Instant now = Instant.now();
                List<Bson> filters = new ArrayList<>(List.of(
                    eq("sender", target.toString()),
                    eq("channel", channel.name().toLowerCase()),
                    gte("sent_at", now.minusSeconds(600).toEpochMilli()),
                    lt("sent_at", now.toEpochMilli())
                ));

                if (channel == ChatChannel.PRIVATE_MESSAGE) {
                    filters.add(eq("recipient", sender.toString()));
                }
                if (channel == ChatChannel.PARTY) {
                    // don't show someone the messages of a party they aren't part of
                    Party party = Cytosis.get(PartyManager.class).getPlayerParty(target);
                    if (party == null || !party.getAllPlayers().contains(sender)) throw new NoContextException();
                }

                List<ChatMessage> messages = Cytosis.get(MongoDatabase.class).getDocuments(
                    "player-messages",
                    ChatMessage.CODEC,
                    and(filters)
                );

                if (messages.isEmpty()) throw new NoContextException();

                ReportContext<ChatReport> ctx = new ChatReportContext(messages, channel);
                Report<ChatReport> report = Report.create(this, ctx, sender, target);

                Component summary = Msg.mm("""
                        <green>Channel:</green> <aqua>%s</aqua>
                        <green>Messages:</green> <aqua>%d</aqua>
                        
                        <green>Messages:</green>""",
                    Utils.captializeFirstLetters(channel.name().replace("_", " ").toLowerCase()), messages.size());
                for (ChatMessage message : messages.subList(0, Math.min(messages.size(), 10))) {
                    summary = summary.append(Component.text("\n  > " + message.content()));
                }
                if (messages.size() > 10) {
                    summary = summary.append(Msg.mm("\n<dark_gray><i>+ %d more...", messages.size() - 10));
                }

                return Cytosis.get(ReportManager.class).getSubmitMenu(user, report, summary);
            });
        }

        private static class NoContextException extends RuntimeException {

        }
    }
}
