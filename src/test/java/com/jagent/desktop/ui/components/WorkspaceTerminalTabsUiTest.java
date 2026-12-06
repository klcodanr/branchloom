package com.jagent.desktop.ui.components.terminal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.jagent.desktop.models.TerminalId;
import com.jagent.desktop.services.terminal.TerminalRuntime;
import com.jagent.desktop.services.terminal.TerminalState;
import com.jagent.desktop.ui.components.Theme;
import com.jagent.desktop.ui.components.WorkspaceTerminalTabs;
import com.jediterm.terminal.TtyConnector;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import org.assertj.swing.edt.GuiActionRunner;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class WorkspaceTerminalTabsUiTest {
    private static final Path TEMP_DIRECTORY = Path.of(System.getProperty("java.io.tmpdir"));
    private static final String SUMMARY_TAB = "Summary";
    private static final String TERMINAL_TAB = "Terminal";
    private static final String LONG_TITLE =
            "12345678901234567890123456789012345678901234567890123456789012345";
    private static final String TRUNCATED_LONG_TITLE =
            "1234567890123456789012345678901234567890123456789012345678901...";

    @BeforeAll
    static void configureTheme() {
        Theme.apply(Theme.FlatLafTheme.LIGHT);
    }

    @Test
    void mountsWithoutStartingUnselectedTerminal() {
        final CountingTerminalRuntime firstRuntime = new CountingTerminalRuntime();
        final CountingTerminalRuntime secondRuntime = new CountingTerminalRuntime();
        final TerminalPanel firstPanel =
                GuiActionRunner.execute(
                        () ->
                                TerminalPanelTestSupport.create(
                                        firstRuntime,
                                        ignored -> {},
                                        new com.jagent.desktop.services.dialog
                                                .HeadlessDialogService()));
        final TerminalPanel secondPanel =
                GuiActionRunner.execute(
                        () ->
                                TerminalPanelTestSupport.create(
                                        secondRuntime,
                                        ignored -> {},
                                        new com.jagent.desktop.services.dialog
                                                .HeadlessDialogService()));
        final JTabbedPane tabs = GuiActionRunner.execute(() -> new JTabbedPane());
        final WorkspaceTerminalTabs terminalTabs =
                GuiActionRunner.execute(
                        () ->
                                new WorkspaceTerminalTabs(
                                        tabs,
                                        (terminal, id) -> {},
                                        (t, n) -> {},
                                        new com.jagent.desktop.services.dialog
                                                .HeadlessDialogService()));

        GuiActionRunner.execute(() -> tabs.addTab(SUMMARY_TAB, new JPanel()));
        GuiActionRunner.execute(
                () ->
                        terminalTabs.mount(
                                TERMINAL_TAB + " 1", TerminalId.create(), firstPanel, false));
        GuiActionRunner.execute(
                () ->
                        terminalTabs.mount(
                                TERMINAL_TAB + " 2", TerminalId.create(), secondPanel, true));

        assertEquals(0, firstRuntime.startCount(), "unselected tab should not auto-start");
        assertEquals(1, secondRuntime.startCount(), "selected tab should start once");

        GuiActionRunner.execute(firstPanel::dispose);
        GuiActionRunner.execute(secondPanel::dispose);
    }

    @Test
    void focusesNewlySelectedTerminalTab() {
        final CountingTerminalRuntime runtime = new CountingTerminalRuntime();
        final TerminalPanel panel =
                GuiActionRunner.execute(
                        () ->
                                TerminalPanelTestSupport.create(
                                        runtime,
                                        ignored -> {},
                                        new com.jagent.desktop.services.dialog
                                                .HeadlessDialogService()));
        final JTabbedPane tabs = GuiActionRunner.execute(() -> new JTabbedPane());
        final WorkspaceTerminalTabs terminalTabs =
                GuiActionRunner.execute(
                        () ->
                                new WorkspaceTerminalTabs(
                                        tabs,
                                        (terminal, id) -> {},
                                        (t, n) -> {},
                                        new com.jagent.desktop.services.dialog
                                                .HeadlessDialogService()));

        GuiActionRunner.execute(() -> tabs.addTab(SUMMARY_TAB, new JPanel()));
        GuiActionRunner.execute(
                () -> terminalTabs.mount(TERMINAL_TAB, TerminalId.create(), panel, true));
        GuiActionRunner.execute(() -> {});

        assertSame(panel, tabs.getSelectedComponent(), "new terminal tab should be selected");

        GuiActionRunner.execute(panel::dispose);
    }

    @Test
    void startsWhenTabBecomesSelectedAndOnlyStartsOnce() {
        final CountingTerminalRuntime runtime = new CountingTerminalRuntime();
        final TerminalPanel panel =
                GuiActionRunner.execute(
                        () ->
                                TerminalPanelTestSupport.create(
                                        runtime,
                                        ignored -> {},
                                        new com.jagent.desktop.services.dialog
                                                .HeadlessDialogService()));
        final JTabbedPane tabs = GuiActionRunner.execute(() -> new JTabbedPane());
        final WorkspaceTerminalTabs terminalTabs =
                GuiActionRunner.execute(
                        () ->
                                new WorkspaceTerminalTabs(
                                        tabs,
                                        (terminal, id) -> {},
                                        (t, n) -> {},
                                        new com.jagent.desktop.services.dialog
                                                .HeadlessDialogService()));

        GuiActionRunner.execute(() -> tabs.addTab(SUMMARY_TAB, new JPanel()));
        GuiActionRunner.execute(
                () -> terminalTabs.mount(TERMINAL_TAB, TerminalId.create(), panel, false));
        assertEquals(0, runtime.startCount(), "tab should not start before being selected");

        GuiActionRunner.execute(() -> tabs.setSelectedComponent(panel));
        GuiActionRunner.execute(() -> tabs.setSelectedIndex(0));
        GuiActionRunner.execute(() -> tabs.setSelectedComponent(panel));

        assertEquals(1, runtime.startCount(), "tab should only start once");

        GuiActionRunner.execute(panel::dispose);
    }

    @Test
    void updatesTabTitleAndNotifiesRenameCallbackWhenTerminalTitleChanges() {
        final CountingTerminalRuntime runtime = new CountingTerminalRuntime();
        final AtomicReference<String> renamedTitle = new AtomicReference<>();
        final TerminalPanel panel =
                GuiActionRunner.execute(
                        () ->
                                TerminalPanelTestSupport.create(
                                        runtime,
                                        ignored -> {},
                                        new com.jagent.desktop.services.dialog
                                                .HeadlessDialogService()));
        final JTabbedPane tabs = GuiActionRunner.execute(() -> new JTabbedPane());
        final WorkspaceTerminalTabs terminalTabs =
                GuiActionRunner.execute(
                        () ->
                                new WorkspaceTerminalTabs(
                                        tabs,
                                        (terminal, id) -> {},
                                        (terminal, title) -> renamedTitle.set(title),
                                        new com.jagent.desktop.services.dialog
                                                .HeadlessDialogService()));

        GuiActionRunner.execute(() -> tabs.addTab(SUMMARY_TAB, new JPanel()));
        GuiActionRunner.execute(
                () -> terminalTabs.mount(TERMINAL_TAB, TerminalId.create(), panel, false));
        GuiActionRunner.execute(() -> TerminalPanelTestSupport.title(panel, "Build Logs"));
        GuiActionRunner.execute(() -> {});

        assertEquals("Build Logs", tabs.getTitleAt(1), "terminal title should update tab title");
        assertEquals(
                "Build Logs",
                renamedTitle.get(),
                "title updates should flow through the rename callback");

        GuiActionRunner.execute(panel::dispose);
    }

    @Test
    void clearsTitleListenerWhenDetachingTabs() {
        final CountingTerminalRuntime runtime = new CountingTerminalRuntime();
        final AtomicReference<String> renamedTitle = new AtomicReference<>();
        final TerminalPanel panel =
                GuiActionRunner.execute(
                        () ->
                                TerminalPanelTestSupport.create(
                                        runtime,
                                        ignored -> {},
                                        new com.jagent.desktop.services.dialog
                                                .HeadlessDialogService()));
        final JTabbedPane tabs = GuiActionRunner.execute(() -> new JTabbedPane());
        final WorkspaceTerminalTabs terminalTabs =
                GuiActionRunner.execute(
                        () ->
                                new WorkspaceTerminalTabs(
                                        tabs,
                                        (terminal, id) -> {},
                                        (terminal, title) -> renamedTitle.set(title),
                                        new com.jagent.desktop.services.dialog
                                                .HeadlessDialogService()));

        GuiActionRunner.execute(() -> tabs.addTab(SUMMARY_TAB, new JPanel()));
        GuiActionRunner.execute(
                () -> terminalTabs.mount(TERMINAL_TAB, TerminalId.create(), panel, false));
        GuiActionRunner.execute(terminalTabs::detach);
        GuiActionRunner.execute(() -> TerminalPanelTestSupport.title(panel, "Detached"));
        GuiActionRunner.execute(() -> {});

        assertTrue(renamedTitle.get() == null, "detached tabs should not receive title updates");

        GuiActionRunner.execute(panel::dispose);
    }

    @Test
    void truncatesLongRenamedTerminalTitle() {
        final CountingTerminalRuntime runtime = new CountingTerminalRuntime();
        final AtomicReference<String> renamedTitle = new AtomicReference<>();
        final TerminalPanel panel =
                GuiActionRunner.execute(
                        () ->
                                TerminalPanelTestSupport.create(
                                        runtime,
                                        ignored -> {},
                                        new com.jagent.desktop.services.dialog
                                                .HeadlessDialogService()));
        final JTabbedPane tabs = GuiActionRunner.execute(() -> new JTabbedPane());
        final WorkspaceTerminalTabs terminalTabs =
                GuiActionRunner.execute(
                        () ->
                                new WorkspaceTerminalTabs(
                                        tabs,
                                        (terminal, id) -> {},
                                        (terminal, title) -> renamedTitle.set(title),
                                        new com.jagent.desktop.services.dialog
                                                .HeadlessDialogService()));

        GuiActionRunner.execute(() -> tabs.addTab(SUMMARY_TAB, new JPanel()));
        GuiActionRunner.execute(
                () -> terminalTabs.mount(TERMINAL_TAB, TerminalId.create(), panel, true));
        GuiActionRunner.execute(() -> TerminalPanelTestSupport.title(panel, LONG_TITLE));
        GuiActionRunner.execute(() -> {});

        assertEquals(
                TRUNCATED_LONG_TITLE,
                tabs.getTitleAt(1),
                "long terminal title should be truncated for display");
        assertEquals(
                TRUNCATED_LONG_TITLE,
                renamedTitle.get(),
                "persisted terminal title should use truncated value");

        GuiActionRunner.execute(panel::dispose);
    }

    @Test
    void closesTerminalWhenNoChildProcessIsRunning() {
        final CountingTerminalRuntime runtime = new CountingTerminalRuntime();
        final TerminalPanel panel =
                GuiActionRunner.execute(
                        () ->
                                TerminalPanelTestSupport.create(
                                        runtime,
                                        ignored -> {},
                                        new com.jagent.desktop.services.dialog
                                                .HeadlessDialogService()));
        final JTabbedPane tabs = GuiActionRunner.execute(() -> new JTabbedPane());
        final AtomicReference<Boolean> closed = new AtomicReference<>();
        final WorkspaceTerminalTabs terminalTabs =
                GuiActionRunner.execute(
                        () ->
                                new WorkspaceTerminalTabs(
                                        tabs,
                                        (terminal, id) -> closed.set(true),
                                        (terminal, title) -> {},
                                        new com.jagent.desktop.services.dialog
                                                .HeadlessDialogService()));

        GuiActionRunner.execute(() -> tabs.addTab(SUMMARY_TAB, new JPanel()));
        GuiActionRunner.execute(
                () -> terminalTabs.mount(TERMINAL_TAB, TerminalId.create(), panel, true));
        GuiActionRunner.execute(terminalTabs::closeActive);

        assertEquals(1, tabs.getTabCount(), "idle terminal should close without confirmation");
        assertEquals(Boolean.TRUE, closed.get(), "close should notify the owner");
    }

    @Test
    void closesEveryTerminalTabAndLeavesOtherTabsOpen() {
        final TerminalPanel firstPanel =
                GuiActionRunner.execute(
                        () ->
                                TerminalPanelTestSupport.create(
                                        new CountingTerminalRuntime(),
                                        ignored -> {},
                                        new com.jagent.desktop.services.dialog
                                                .HeadlessDialogService()));
        final TerminalPanel secondPanel =
                GuiActionRunner.execute(
                        () ->
                                TerminalPanelTestSupport.create(
                                        new CountingTerminalRuntime(),
                                        ignored -> {},
                                        new com.jagent.desktop.services.dialog
                                                .HeadlessDialogService()));
        final JTabbedPane tabs = GuiActionRunner.execute(() -> new JTabbedPane());
        final WorkspaceTerminalTabs terminalTabs =
                GuiActionRunner.execute(
                        () ->
                                new WorkspaceTerminalTabs(
                                        tabs,
                                        (terminal, id) -> {},
                                        (terminal, title) -> {},
                                        new com.jagent.desktop.services.dialog
                                                .HeadlessDialogService()));

        GuiActionRunner.execute(
                () -> {
                    tabs.addTab(SUMMARY_TAB, new JPanel());
                    terminalTabs.mount("First terminal", TerminalId.create(), firstPanel, false);
                    terminalTabs.mount("Second terminal", TerminalId.create(), secondPanel, false);
                });

        assertTrue(GuiActionRunner.execute(terminalTabs::closeAll), "all terminals should close");
        assertEquals(1, tabs.getTabCount(), "non-terminal tabs should remain open");
        assertTrue(terminalTabs.ids().isEmpty(), "closed terminals should be removed");
    }

    @Test
    void ignoresInvalidSelectionAndCloseIndexes() {
        final JTabbedPane tabs = GuiActionRunner.execute(() -> new JTabbedPane());
        final WorkspaceTerminalTabs terminalTabs =
                GuiActionRunner.execute(
                        () ->
                                new WorkspaceTerminalTabs(
                                        tabs,
                                        (terminal, id) -> {},
                                        (t, n) -> {},
                                        new com.jagent.desktop.services.dialog
                                                .HeadlessDialogService()));

        GuiActionRunner.execute(
                () -> {
                    terminalTabs.select(0);
                    terminalTabs.select(3);
                    terminalTabs.close(-1);
                    terminalTabs.close(0);
                });

        assertEquals(0, tabs.getTabCount(), "invalid tab operations should be ignored");
        assertTrue(terminalTabs.ids().isEmpty(), "invalid operations should not add terminals");
    }

    @Test
    void removesExistingParentBeforeMountingAndIgnoresInvalidTitles() {
        final CountingTerminalRuntime runtime = new CountingTerminalRuntime();
        final TerminalPanel panel =
                GuiActionRunner.execute(
                        () ->
                                TerminalPanelTestSupport.create(
                                        runtime,
                                        ignored -> {},
                                        new com.jagent.desktop.services.dialog
                                                .HeadlessDialogService()));
        final JPanel originalParent = GuiActionRunner.execute(() -> new JPanel());
        final JTabbedPane tabs = GuiActionRunner.execute(() -> new JTabbedPane());
        final WorkspaceTerminalTabs terminalTabs =
                GuiActionRunner.execute(
                        () ->
                                new WorkspaceTerminalTabs(
                                        tabs,
                                        (terminal, id) -> {},
                                        (t, n) -> {},
                                        new com.jagent.desktop.services.dialog
                                                .HeadlessDialogService()));

        GuiActionRunner.execute(
                () -> {
                    originalParent.add(panel);
                    terminalTabs.mount(TERMINAL_TAB, TerminalId.create(), panel, false);
                    TerminalPanelTestSupport.title(panel, " ");
                    TerminalPanelTestSupport.title(panel, null);
                });

        assertEquals(0, originalParent.getComponentCount(), "mount should remove the old parent");
        assertEquals(
                TERMINAL_TAB, tabs.getTitleAt(0), "invalid titles should not replace tab title");
        GuiActionRunner.execute(panel::dispose);
    }

    @Test
    void exposesMountedTerminalIdsAndClosesByIndex() {
        final CountingTerminalRuntime runtime = new CountingTerminalRuntime();
        final TerminalPanel panel =
                GuiActionRunner.execute(
                        () ->
                                TerminalPanelTestSupport.create(
                                        runtime,
                                        ignored -> {},
                                        new com.jagent.desktop.services.dialog
                                                .HeadlessDialogService()));
        final TerminalId terminalId = TerminalId.create();
        final JTabbedPane tabs = GuiActionRunner.execute(() -> new JTabbedPane());
        final AtomicReference<TerminalId> closedId = new AtomicReference<>();
        final WorkspaceTerminalTabs terminalTabs =
                GuiActionRunner.execute(
                        () ->
                                new WorkspaceTerminalTabs(
                                        tabs,
                                        (terminal, id) -> closedId.set(id),
                                        (terminal, title) -> {},
                                        new com.jagent.desktop.services.dialog
                                                .HeadlessDialogService()));

        GuiActionRunner.execute(() -> terminalTabs.mount(TERMINAL_TAB, terminalId, panel, false));
        assertEquals(
                terminalId, terminalTabs.ids().get(panel), "mounted terminal ID should be tracked");

        GuiActionRunner.execute(() -> terminalTabs.close(0));
        assertEquals(terminalId, closedId.get(), "closing by index should notify the owner ID");
        assertTrue(
                terminalTabs.ids().isEmpty(), "closed terminals should be removed from the ID map");
    }

    @Test
    void ignoresDuplicateTitleInstallationAndUnknownTitleUpdates() {
        final CountingTerminalRuntime runtime = new CountingTerminalRuntime();
        final TerminalPanel panel =
                GuiActionRunner.execute(
                        () ->
                                TerminalPanelTestSupport.create(
                                        runtime,
                                        ignored -> {},
                                        new com.jagent.desktop.services.dialog
                                                .HeadlessDialogService()));
        final JTabbedPane tabs = GuiActionRunner.execute(() -> new JTabbedPane());
        final AtomicReference<String> renamed = new AtomicReference<>();
        final WorkspaceTerminalTabs terminalTabs =
                GuiActionRunner.execute(
                        () ->
                                new WorkspaceTerminalTabs(
                                        tabs,
                                        (terminal, id) -> {},
                                        (terminal, title) -> renamed.set(title),
                                        new com.jagent.desktop.services.dialog
                                                .HeadlessDialogService()));

        GuiActionRunner.execute(
                () -> {
                    terminalTabs.mount("First", TerminalId.create(), panel, false);
                    terminalTabs.mount("Second", TerminalId.create(), panel, false);
                    TerminalPanelTestSupport.title(panel, "Updated");
                });
        GuiActionRunner.execute(() -> {});

        assertEquals(
                1, tabs.getTabCount(), "mounting the same panel should not duplicate its parent");
        assertEquals("Updated", tabs.getTitleAt(0), "known terminal title should update");
        assertEquals("Updated", renamed.get(), "known title updates should notify the owner");

        GuiActionRunner.execute(terminalTabs::detach);
        assertTrue(terminalTabs.ids().isEmpty(), "detach should clear terminal IDs");
        GuiActionRunner.execute(panel::dispose);
    }

    private static final class CountingTerminalRuntime extends TerminalRuntime {
        private Consumer<TerminalState> listener = ignored -> {};
        private TerminalState state = TerminalState.STARTING;
        private int startCount;

        private CountingTerminalRuntime() {
            super("fake", TEMP_DIRECTORY, TEMP_DIRECTORY.resolve("fake-history").toString());
        }

        @Override
        public void start(
                final Consumer<TtyConnector> attach,
                final Consumer<Exception> failed,
                final java.util.Map<String, String> environment) {
            startCount++;
            state = TerminalState.WORKING;
            listener.accept(state);
        }

        @Override
        public void onStateChanged(final Consumer<TerminalState> stateListener) {
            listener = stateListener == null ? ignored -> {} : stateListener;
            listener.accept(state);
        }

        @Override
        public TerminalState state() {
            return state;
        }

        @Override
        public void stop() {
            state = TerminalState.STOPPED;
            listener.accept(state);
        }

        private int startCount() {
            return startCount;
        }
    }
}
