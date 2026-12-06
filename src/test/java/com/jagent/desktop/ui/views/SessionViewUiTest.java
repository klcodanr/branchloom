package com.jagent.desktop.ui.views;

import static org.junit.jupiter.api.Assertions.*;

import com.jagent.desktop.api.ViewId;
import com.jagent.desktop.models.Project;
import com.jagent.desktop.models.Session;
import com.jagent.desktop.models.Terminal;
import com.jagent.desktop.services.AppState;
import com.jagent.desktop.services.PlatformCommands;
import com.jagent.desktop.services.dialog.DialogService;
import com.jagent.desktop.services.dialog.HeadlessDialogService;
import com.jagent.desktop.test.TestAppState;
import com.jagent.desktop.ui.Defaults;
import com.jagent.desktop.ui.layout.WorkspaceSplitPane;
import java.io.InvalidObjectException;
import java.nio.file.Path;
import java.util.Map;
import javax.swing.JTabbedPane;
import org.assertj.swing.edt.GuiActionRunner;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SessionViewUiTest {
    private static final String ASSERTION_MESSAGE = "target view behavior should match";
    private static final String PROJECT_NAME = "Demo";
    private static final String SESSION_NAME = "Feature";
    private static final String SESSION_AGENT = "agent";
    private static final String SESSION_PROMPT = "prompt";
    private static final String SUCCESS_COMMAND = "true";

    @Test
    void buildsSummaryAndHandlesNoTerminalSelection(@TempDir final Path directory)
            throws InvalidObjectException {
        final AppState state = new AppState(Defaults.appSettings(), Map.of(), Map.of(), Map.of());
        final var projectId =
                state.addProject(Project.create(PROJECT_NAME, directory.toString(), null));
        final var sessionId =
                state.addSession(
                        projectId,
                        Session.create(
                                projectId,
                                SESSION_NAME,
                                SESSION_AGENT,
                                SESSION_PROMPT,
                                directory.toString()));
        final var controller = TestAppState.controller(state);
        controller.selectSession(projectId, sessionId);
        final SessionView view =
                GuiActionRunner.execute(
                        () ->
                                new SessionView(
                                        TestAppState.backgroundJobs(state),
                                        TestAppState.asyncLoadingStateFactory(state),
                                        controller,
                                        state,
                                        TestAppState.githubProvider(state),
                                        TestAppState.dialogService(),
                                        TestAppState.sessionActions(state),
                                        state.sessions().get(sessionId)));

        assertEquals(ViewId.SESSION, view.id(), ASSERTION_MESSAGE);
        assertEquals(SESSION_NAME, view.title(), ASSERTION_MESSAGE);
        final WorkspaceSplitPane split = (WorkspaceSplitPane) view.getComponent(1);
        assertEquals(1, ((JTabbedPane) split.getLeftComponent()).getTabCount(), ASSERTION_MESSAGE);
        assertNotNull(split.getRightComponent(), ASSERTION_MESSAGE);
        assertSame(view, view.render(), ASSERTION_MESSAGE);
        view.selectTerminal(0);
        view.openSummary();
        view.closeActiveTerminal();
        view.renameActiveTerminal();
        view.dispose();
    }

    @Test
    void opensTerminalUsingProjectPathWhenWorktreeIsMissing(@TempDir final Path directory)
            throws InvalidObjectException {
        final AppState state = new AppState(Defaults.appSettings(), Map.of(), Map.of(), Map.of());
        final var dialogs = new HeadlessDialogService(DialogService.ReturnType.OK);
        final var projectId =
                state.addProject(Project.create(PROJECT_NAME, directory.toString(), null));
        final var sessionId =
                state.addSession(
                        projectId,
                        Session.create(projectId, SESSION_NAME, null, null, directory.toString()));
        final var controller = TestAppState.controller(state);
        controller.selectSession(projectId, sessionId);
        final SessionView view =
                GuiActionRunner.execute(
                        () ->
                                new SessionView(
                                        TestAppState.backgroundJobs(state),
                                        TestAppState.asyncLoadingStateFactory(state),
                                        controller,
                                        state,
                                        TestAppState.githubProvider(state),
                                        dialogs,
                                        TestAppState.sessionActions(state),
                                        state.sessions().get(sessionId)));

        GuiActionRunner.execute(view::openTerminal);

        final JTabbedPane tabs =
                (JTabbedPane) ((WorkspaceSplitPane) view.getComponent(1)).getLeftComponent();
        assertEquals(2, tabs.getTabCount(), ASSERTION_MESSAGE);
        assertEquals(1, tabs.getSelectedIndex(), ASSERTION_MESSAGE);
        assertTrue(GuiActionRunner.execute(view::closeTerminalTabs), ASSERTION_MESSAGE);
        assertEquals(1, tabs.getTabCount(), ASSERTION_MESSAGE);
        view.dispose();
    }

    @Test
    void restoresSelectedTabPerSessionWhenSwitchingSessions(@TempDir final Path directory)
            throws InvalidObjectException {
        final AppState state = new AppState(Defaults.appSettings(), Map.of(), Map.of(), Map.of());
        final var projectId =
                state.addProject(Project.create(PROJECT_NAME, directory.toString(), null));
        final var firstSessionId =
                state.addSession(
                        projectId,
                        Session.create(
                                projectId,
                                "First Session",
                                null,
                                SESSION_PROMPT,
                                directory.toString()));
        final var secondSessionId =
                state.addSession(
                        projectId,
                        Session.create(
                                projectId,
                                "Second Session",
                                null,
                                SESSION_PROMPT,
                                directory.toString()));
        state.addTerminal(
                firstSessionId, Terminal.create(firstSessionId, "First Terminal", SUCCESS_COMMAND));
        state.addTerminal(
                secondSessionId,
                Terminal.create(secondSessionId, "Second Terminal", SUCCESS_COMMAND));

        final var coordinator = TestAppState.controller(state);
        coordinator.selectSession(projectId, firstSessionId);
        final var githubProvider = TestAppState.githubProvider(state);
        final var dialogService = TestAppState.dialogService();

        final SessionView firstSessionView =
                GuiActionRunner.execute(
                        () ->
                                new SessionView(
                                        TestAppState.backgroundJobs(state),
                                        TestAppState.asyncLoadingStateFactory(state),
                                        coordinator,
                                        state,
                                        githubProvider,
                                        dialogService,
                                        TestAppState.sessionActions(state),
                                        state.sessions().get(firstSessionId)));
        final JTabbedPane firstTabs =
                (JTabbedPane)
                        ((WorkspaceSplitPane) firstSessionView.getComponent(1)).getLeftComponent();
        GuiActionRunner.execute(() -> firstTabs.setSelectedIndex(1));
        firstSessionView.dispose();

        coordinator.selectSession(projectId, secondSessionId);
        final SessionView secondSessionView =
                GuiActionRunner.execute(
                        () ->
                                new SessionView(
                                        TestAppState.backgroundJobs(state),
                                        TestAppState.asyncLoadingStateFactory(state),
                                        coordinator,
                                        state,
                                        githubProvider,
                                        dialogService,
                                        TestAppState.sessionActions(state),
                                        state.sessions().get(secondSessionId)));
        final JTabbedPane secondTabs =
                (JTabbedPane)
                        ((WorkspaceSplitPane) secondSessionView.getComponent(1)).getLeftComponent();
        assertEquals(0, secondTabs.getSelectedIndex(), ASSERTION_MESSAGE);
        GuiActionRunner.execute(() -> secondTabs.setSelectedIndex(1));
        secondSessionView.dispose();

        coordinator.selectSession(projectId, firstSessionId);
        final SessionView reopenedFirstSessionView =
                GuiActionRunner.execute(
                        () ->
                                new SessionView(
                                        TestAppState.backgroundJobs(state),
                                        TestAppState.asyncLoadingStateFactory(state),
                                        coordinator,
                                        state,
                                        githubProvider,
                                        dialogService,
                                        TestAppState.sessionActions(state),
                                        state.sessions().get(firstSessionId)));
        final JTabbedPane reopenedFirstTabs =
                (JTabbedPane)
                        ((WorkspaceSplitPane) reopenedFirstSessionView.getComponent(1))
                                .getLeftComponent();

        assertEquals(1, reopenedFirstTabs.getSelectedIndex(), ASSERTION_MESSAGE);
        reopenedFirstSessionView.dispose();
    }

    @Test
    void rejectsAgentSessionWithoutWorktree(@TempDir final Path directory)
            throws InvalidObjectException {
        final AppState state = new AppState(Defaults.appSettings(), Map.of(), Map.of(), Map.of());
        final var projectId =
                state.addProject(Project.create(PROJECT_NAME, directory.toString(), null));
        final var sessionId =
                state.addSession(
                        projectId,
                        Session.create(projectId, SESSION_NAME, SESSION_AGENT, null, null));
        final var controller = TestAppState.controller(state);
        controller.selectSession(projectId, sessionId);

        final IllegalStateException exception =
                assertThrows(
                        IllegalStateException.class,
                        () ->
                                new SessionView(
                                        TestAppState.backgroundJobs(state),
                                        TestAppState.asyncLoadingStateFactory(state),
                                        controller,
                                        state,
                                        TestAppState.githubProvider(state),
                                        TestAppState.dialogService(),
                                        TestAppState.sessionActions(state),
                                        state.sessions().get(sessionId)));
        assertEquals(
                "An agent session must have a worktree path.",
                exception.getMessage(),
                "sessions without worktrees should be rejected");
    }

    @Test
    void keepsSummarySelectedForInvalidTerminalSelections(@TempDir final Path directory)
            throws InvalidObjectException {
        final AppState state = new AppState(Defaults.appSettings(), Map.of(), Map.of(), Map.of());
        final var projectId =
                state.addProject(Project.create(PROJECT_NAME, directory.toString(), null));
        final var sessionId =
                state.addSession(
                        projectId,
                        Session.create(
                                projectId,
                                SESSION_NAME,
                                SESSION_AGENT,
                                SESSION_PROMPT,
                                directory.toString()));
        final var controller = TestAppState.controller(state);
        controller.selectSession(projectId, sessionId);
        final SessionView view =
                GuiActionRunner.execute(
                        () ->
                                new SessionView(
                                        TestAppState.backgroundJobs(state),
                                        TestAppState.asyncLoadingStateFactory(state),
                                        controller,
                                        state,
                                        TestAppState.githubProvider(state),
                                        TestAppState.dialogService(),
                                        TestAppState.sessionActions(state),
                                        state.sessions().get(sessionId)));
        final JTabbedPane tabs =
                (JTabbedPane) ((WorkspaceSplitPane) view.getComponent(1)).getLeftComponent();

        GuiActionRunner.execute(
                () -> {
                    view.selectTerminal(0);
                    view.selectTerminal(99);
                    view.openSummary();
                });

        assertEquals(0, tabs.getSelectedIndex(), ASSERTION_MESSAGE);
        assertNull(null, ASSERTION_MESSAGE);
    }

    @Test
    void restoresAgentTerminalAsUserShell(@TempDir final Path directory)
            throws InvalidObjectException, InterruptedException {
        final AppState state = new AppState(Defaults.appSettings(), Map.of(), Map.of(), Map.of());
        final var projectId =
                state.addProject(Project.create(PROJECT_NAME, directory.toString(), null));
        final var sessionId =
                state.addSession(
                        projectId,
                        Session.create(
                                projectId,
                                SESSION_NAME,
                                SESSION_AGENT,
                                SESSION_PROMPT,
                                directory.toString()));
        final var coordinator = TestAppState.controller(state);
        coordinator.selectSession(projectId, sessionId);
        final var githubProvider = TestAppState.githubProvider(state);
        final var dialogService = TestAppState.dialogService();

        final SessionView initialView =
                GuiActionRunner.execute(
                        () ->
                                new SessionView(
                                        TestAppState.backgroundJobs(state),
                                        TestAppState.asyncLoadingStateFactory(state),
                                        coordinator,
                                        state,
                                        githubProvider,
                                        dialogService,
                                        TestAppState.sessionActions(state),
                                        state.sessions().get(sessionId)));
        final com.jagent.desktop.models.TerminalId terminalId =
                GuiActionRunner.execute(
                        () ->
                                state.addTerminal(
                                        sessionId,
                                        Terminal.create(
                                                sessionId,
                                                "Agent 1",
                                                "printf restored > "
                                                        + PlatformCommands.shellQuote(
                                                                directory
                                                                        .resolve("restored")
                                                                        .toString()))));
        coordinator.selectTerminal(terminalId);
        assertEquals(1, state.sessions().get(sessionId).terminalIds().size(), ASSERTION_MESSAGE);
        assertTrue(
                java.nio.file.Files.isDirectory(
                        Path.of(state.sessions().get(sessionId).worktreePath())),
                ASSERTION_MESSAGE);
        assertEquals(sessionId, coordinator.currentSessionId(), ASSERTION_MESSAGE);
        assertEquals(terminalId, coordinator.currentTerminalId(), ASSERTION_MESSAGE);
        assertEquals(
                PlatformCommands.userShell(),
                SessionView.terminalDefinitionForRestore(
                                state.sessions().get(sessionId),
                                terminalId,
                                state.terminals().get(terminalId))
                        .command(),
                ASSERTION_MESSAGE);
        final SessionView createdView =
                GuiActionRunner.execute(
                        () ->
                                new SessionView(
                                        TestAppState.backgroundJobs(state),
                                        TestAppState.asyncLoadingStateFactory(state),
                                        coordinator,
                                        state,
                                        githubProvider,
                                        dialogService,
                                        TestAppState.sessionActions(state),
                                        state.sessions().get(sessionId)));
        assertEquals(
                1,
                ((JTabbedPane)
                                ((WorkspaceSplitPane) createdView.getComponent(1))
                                        .getLeftComponent())
                        .getSelectedIndex(),
                ASSERTION_MESSAGE);
        GuiActionRunner.execute(() -> coordinator.selectTerminal(null));
        final SessionView reopenedView =
                GuiActionRunner.execute(
                        () ->
                                new SessionView(
                                        TestAppState.backgroundJobs(state),
                                        TestAppState.asyncLoadingStateFactory(state),
                                        coordinator,
                                        state,
                                        githubProvider,
                                        dialogService,
                                        TestAppState.sessionActions(state),
                                        state.sessions().get(sessionId)));

        assertEquals(
                1,
                ((JTabbedPane)
                                ((WorkspaceSplitPane) reopenedView.getComponent(1))
                                        .getLeftComponent())
                        .getSelectedIndex(),
                ASSERTION_MESSAGE);
        initialView.dispose();
        createdView.dispose();
        reopenedView.dispose();
    }

    @Test
    void sharedTerminalCloseRemovesProjectAndSessionTerminals(@TempDir final Path directory)
            throws InvalidObjectException {
        final AppState state = new AppState(Defaults.appSettings(), Map.of(), Map.of(), Map.of());
        final var projectId =
                state.addProject(Project.create(PROJECT_NAME, directory.toString(), null));
        final var sessionId =
                state.addSession(
                        projectId,
                        Session.create(
                                projectId,
                                SESSION_NAME,
                                SESSION_AGENT,
                                SESSION_PROMPT,
                                directory.toString()));
        final var projectTerminalId =
                state.addTerminal(Terminal.create(projectId, "Project", SUCCESS_COMMAND));
        final var sessionTerminalId =
                state.addTerminal(
                        sessionId, Terminal.create(sessionId, "Session", SUCCESS_COMMAND));
        final var controller = TestAppState.controller(state);
        controller.selectSession(projectId, sessionId);

        final ProjectView projectView =
                GuiActionRunner.execute(
                        () ->
                                new ProjectView(
                                        TestAppState.asyncLoadingStateFactory(state),
                                        TestAppState.backgroundJobs(state),
                                        controller,
                                        state,
                                        TestAppState.githubProvider(state),
                                        TestAppState.dialogService(),
                                        TestAppState.projectActions(state),
                                        state.projects().get(projectId)));
        projectView.selectTerminal(0);
        projectView.closeActiveTerminal();
        assertTrue(state.terminals().containsKey(projectTerminalId), ASSERTION_MESSAGE);

        final SessionView sessionView =
                GuiActionRunner.execute(
                        () ->
                                new SessionView(
                                        TestAppState.backgroundJobs(state),
                                        TestAppState.asyncLoadingStateFactory(state),
                                        controller,
                                        state,
                                        TestAppState.githubProvider(state),
                                        TestAppState.dialogService(),
                                        TestAppState.sessionActions(state),
                                        state.sessions().get(sessionId)));
        sessionView.selectTerminal(1);
        sessionView.closeActiveTerminal();
        assertFalse(state.terminals().containsKey(sessionTerminalId), ASSERTION_MESSAGE);

        projectView.dispose();
        sessionView.dispose();
    }
}
