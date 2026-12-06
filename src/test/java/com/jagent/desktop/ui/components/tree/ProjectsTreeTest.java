package com.jagent.desktop.ui.components.tree;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.jagent.desktop.models.AppSettings;
import com.jagent.desktop.models.Project;
import com.jagent.desktop.models.Session;
import com.jagent.desktop.services.AppState;
import com.jagent.desktop.test.TestAppState;
import com.jagent.desktop.ui.components.tree.items.GroupTreeItem;
import com.jagent.desktop.ui.components.tree.items.ProjectTreeItem;
import com.jagent.desktop.ui.components.tree.items.SessionTreeItem;
import java.io.InvalidObjectException;
import java.lang.reflect.InvocationTargetException;
import java.util.List;
import javax.swing.JTree;
import javax.swing.SwingUtilities;
import javax.swing.tree.DefaultMutableTreeNode;
import org.junit.jupiter.api.Test;

class ProjectsTreeTest {
    @Test
    void buildsDefaultProjectAndSessionNodes() throws InvalidObjectException {
        final AppState state = TestAppState.empty();
        final var projectId =
                state.addProject(Project.create("Demo", "/tmp/demo", null).withGroup(null));
        final var sessionId =
                state.addSession(
                        projectId, Session.create(projectId, "Feature", "Agent", "Prompt", null));
        final var model = new FilteredTreeModel(new DefaultMutableTreeNode("root"));
        final var tree = new JTree(model);
        final var projects =
                new ProjectsTree(
                        TestAppState.controller(state),
                        state,
                        TestAppState.dialogService(),
                        TestAppState.projectActions(state),
                        TestAppState.sessionActions(state),
                        model,
                        tree);

        final var group = projects.getGroupNodes().get(0);
        final var project = (DefaultMutableTreeNode) group.getChildAt(0);
        final var session = (DefaultMutableTreeNode) project.getChildAt(0);
        assertEquals(
                "Default", ((GroupTreeItem) group.getUserObject()).getId(), "group should default");
        assertEquals(
                projectId,
                ((ProjectTreeItem) project.getUserObject()).getProjectId(),
                "project should be present");
        assertEquals(
                sessionId,
                ((SessionTreeItem) session.getUserObject()).getSessionId(),
                "session should be present");
    }

    @Test
    void respondsToProjectAndSessionLifecycleEvents()
            throws InvalidObjectException, InterruptedException, InvocationTargetException {
        final AppState state = TestAppState.empty();
        final var model = new FilteredTreeModel(new DefaultMutableTreeNode("root"));
        final var tree = new JTree(model);
        final var projects =
                new ProjectsTree(
                        TestAppState.controller(state),
                        state,
                        TestAppState.dialogService(),
                        TestAppState.projectActions(state),
                        TestAppState.sessionActions(state),
                        model,
                        tree);
        final var projectId =
                state.addProject(Project.create("Demo", "/tmp/demo", null).withGroup(null));
        SwingUtilities.invokeAndWait(() -> {});
        assertEquals(
                1,
                projects.getGroupNodes().get(0).getChildCount(),
                "project add should create a node");
        final var sessionId =
                state.addSession(
                        projectId, Session.create(projectId, "Feature", "Agent", "Prompt", null));
        SwingUtilities.invokeAndWait(() -> {});
        assertEquals(
                1,
                ((DefaultMutableTreeNode) projects.getGroupNodes().get(0).getChildAt(0))
                        .getChildCount(),
                "session add should create a node");
        state.removeSession(sessionId);
        state.removeProject(projectId);
        SwingUtilities.invokeAndWait(() -> {});
        assertTrue(
                projects.getGroupNodes().isEmpty(), "removing the project should remove its group");
    }

    @Test
    void reflectsProjectGroupUpdatesIntoNewGroups()
            throws InvalidObjectException, InterruptedException, InvocationTargetException {
        final AppState state = TestAppState.empty();
        final AppSettings settings = state.appSettings();
        state.updateAppSettings(
                new AppSettings(
                        settings.agents(),
                        settings.reviewPrompt(),
                        settings.theme(),
                        settings.tools(),
                        settings.worktreeTemplate(),
                        settings.agentContextPath(),
                        settings.pullRequestFilters(),
                        settings.boards(),
                        settings.jiraEndpoint(),
                        List.of("group-a")));
        final var projectId =
                state.addProject(Project.create("Demo", "/tmp/demo", null).withGroup("group-a"));
        final var sessionId =
                state.addSession(
                        projectId, Session.create(projectId, "Feature", "Agent", "Prompt", null));
        final var unlistedProjectId =
                state.addProject(
                        Project.create("Unlisted", "/tmp/unlisted", null).withGroup("old-group"));
        final var model = new FilteredTreeModel(new DefaultMutableTreeNode("root"));
        final var projects =
                new ProjectsTree(
                        TestAppState.controller(state),
                        state,
                        TestAppState.dialogService(),
                        TestAppState.projectActions(state),
                        TestAppState.sessionActions(state),
                        model,
                        new JTree(model));
        final var root = (DefaultMutableTreeNode) model.getRoot();
        projects.getGroupNodes().forEach(root::add);
        model.reload();

        state.updateProject(projectId, state.projects().get(projectId).withGroup("group-b"));
        state.updateProject(
                unlistedProjectId, state.projects().get(unlistedProjectId).withGroup("group-c"));
        SwingUtilities.invokeAndWait(() -> {});

        assertEquals(2, projects.getGroupNodes().size(), "updated groups should be shown");
        final var group =
                projects.getGroupNodes().stream()
                        .filter(
                                node ->
                                        "group-b"
                                                .equals(
                                                        ((GroupTreeItem) node.getUserObject())
                                                                .getId()))
                        .findFirst()
                        .orElseThrow();
        assertEquals(1, group.getChildCount(), "project should be placed in its new group");
        final var project = (DefaultMutableTreeNode) group.getChildAt(0);
        assertEquals(
                projectId,
                ((ProjectTreeItem) project.getUserObject()).getProjectId(),
                "updated project should remain in the tree");
        assertEquals(
                sessionId,
                ((SessionTreeItem) ((DefaultMutableTreeNode) project.getChildAt(0)).getUserObject())
                        .getSessionId(),
                "moving a project should preserve its session nodes");
        final var unlistedGroup =
                projects.getGroupNodes().stream()
                        .filter(
                                node ->
                                        "group-c"
                                                .equals(
                                                        ((GroupTreeItem) node.getUserObject())
                                                                .getId()))
                        .findFirst()
                        .orElseThrow();
        assertEquals(
                unlistedProjectId,
                ((ProjectTreeItem)
                                ((DefaultMutableTreeNode) unlistedGroup.getChildAt(0))
                                        .getUserObject())
                        .getProjectId(),
                "an updated project without an existing tree node should be added");
    }
}
