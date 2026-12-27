package net.cytonic.cytosis.report;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import net.kyori.adventure.inventory.Book;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import org.jetbrains.annotations.Nullable;

import net.cytonic.cytosis.Cytosis;
import net.cytonic.cytosis.bootstrap.annotations.CytosisComponent;
import net.cytonic.cytosis.config.Snoops;
import net.cytonic.cytosis.data.Database;
import net.cytonic.cytosis.managers.SnooperManager;
import net.cytonic.cytosis.metrics.Metrics;
import net.cytonic.cytosis.metrics.MetricsManager;
import net.cytonic.cytosis.player.CytosisPlayer;
import net.cytonic.cytosis.utils.Msg;
import net.cytonic.cytosis.utils.Players;

@CytosisComponent
public class ReportManager {

    private final List<ReportType<?>> types = new ArrayList<>();
    private final ReportCodec codec = new ReportCodec();

    public ReportManager() {
        for (ReportType<?> type : ReportTypes.builtIn()) {
            registerType(type);
        }
    }

    public void registerType(ReportType<?> type) {
        codec.register(type);
        types.add(type);
    }

    @Nullable
    public ReportType<?> getReportType(String rawKey) {
        return codec.getType(rawKey);
    }

    public ReportCodec getCodec() {
        return codec;
    }

    @SuppressWarnings("unchecked")
    public <T extends ReportType<T>> CompletableFuture<Void> saveReport(Report<T> report) {
        return CompletableFuture.supplyAsync(() -> {
            if (!Cytosis.get(Database.class).logReport(report)) {
                throw new IllegalStateException("Failed to save report " + report.uuid());
            }

            Cytosis.get(MetricsManager.class).addToLongCounter(Metrics.REPORTS_SUBMITTED, 1);

            Cytosis.get(SnooperManager.class)
                .sendSnoop(Snoops.REPORT_SUBMITTED, Msg.snoop("%s submitted report %s against %s for %s.",
                    Players.trueMiniName(report.reporter()), report.uuid(),
                    Players.trueMiniName(report.player()),
                    Msg.toMini(report.type().getDisplayName())));
            return null;
        });
    }

    public Book getTypesMenu(String user, UUID target) {
        Component page = Msg.mm("""
            What are you reporting %s for?
            
            """, user);

        for (ReportType<?> type : types) {
            Component element = Msg.black("<b>»</b> ")
                .append(type.getDisplayName())
                .appendNewline()
                .clickEvent(Msg.callback(p -> p.openBook(type.getCustomizerBook(user, target))));

            page = page.append(element);
        }

        page = page.appendNewline().appendNewline()
            .append(Msg.red("<b>[CANCEL]</b>").clickEvent(ClickEvent.runCommand("dummy")));

        return Book.builder()
            .author(Msg.aqua("CytonicMC"))
            .addPage(page)
            .title(Msg.white("Report Player Options"))
            .build();
    }

    public Book getSubmitMenu(String user, Report<?> report, Component contextSummary) {
        Component page = Msg.mm("""
            You are reporting %s for %s.
            
            <hover:show_text:'%s'><i>[CONTEXT]</i></hover>
            
            Please note: Abuse of our report system may result in disciplinary action against you.
            """, user, Msg.toMini(report.type().getDisplayName()), Msg.toMini(contextSummary));

        page = page.append(Msg.darkGreen("<b>Submit Report</b>")
                .clickEvent(Msg.callback(p -> {
                    saveReport(report).whenComplete((_, throwable) -> {
                        if (throwable != null) {
                            p.error("Failed to save your report. (%s)", throwable.getCause().getMessage());
                            return;
                        }
                        p.success("Your report has been submitted. A member of staff will review it.");
                    });
                    p.closeBook();
                })))
            .appendNewline()
            .append(Msg.red("<b>Cancel Report</b>")
                .clickEvent(Msg.callback(CytosisPlayer::closeBook)));

        return Book.builder()
            .author(Msg.aqua("CytonicMC"))
            .addPage(page)
            .title(Msg.white("Report Player Submit"))
            .build();
    }
}
