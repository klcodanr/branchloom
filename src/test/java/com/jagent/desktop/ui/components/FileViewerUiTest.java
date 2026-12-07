package com.jagent.desktop.ui.components;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.jagent.desktop.test.SwingTestSupport;
import com.jagent.desktop.test.TestGitRepository;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JScrollPane;
import org.assertj.swing.edt.GuiActionRunnable;
import org.assertj.swing.edt.GuiActionRunner;
import org.fife.ui.rsyntaxtextarea.RSyntaxTextArea;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class FileViewerUiTest {
    private static final String TRACKED_FILE = "tracked.txt";
    private static final String CHANGED_STATUS = "Changed";

    @BeforeAll
    static void configureTheme() {
        Theme.apply(Theme.FlatLafTheme.LIGHT);
    }

    @Test
    void loadsTextFileAndShowsDiff() throws IOException, InterruptedException {
        final Path workspace = Files.createTempDirectory("file-viewer-test");
        TestGitRepository.initialize(workspace);
        final Path file = workspace.resolve(TRACKED_FILE);
        Files.writeString(file, "updated\n");
        try {
            final FileViewer viewer =
                    GuiActionRunner.execute(() -> new FileViewer(workspace, file, false));
            waitForStatus(viewer, CHANGED_STATUS);
            assertEquals(
                    "updated\n",
                    source(viewer).getText(),
                    "source viewer should display the file contents");
            assertTrue(
                    diff(viewer).getText().contains(TRACKED_FILE),
                    "diff viewer should display the file header");
            assertTrue(
                    diff(viewer).getHighlightCurrentLine(),
                    "diff viewer should retain current-line selection");
            assertTrue(
                    contrastRatio(diff(viewer).getForeground(), diff(viewer).getBackground())
                            >= 4.5d,
                    "diff text should meet readable contrast against the editor background");
            assertTrue(
                    contrastRatio(
                                    diff(viewer).getForeground(),
                                    diff(viewer).getCurrentLineHighlightColor())
                            >= 4.5d,
                    "diff text should meet readable contrast against the current-line highlight");
        } finally {
            delete(workspace);
        }
    }

    @Test
    void opensInDiffModeWhenRequested() throws IOException, InterruptedException {
        final Path workspace = Files.createTempDirectory("file-viewer-filtered-test");
        TestGitRepository.initialize(workspace);
        final Path file = workspace.resolve(TRACKED_FILE);
        Files.writeString(file, "updated\n");
        try {
            final FileViewer viewer =
                    GuiActionRunner.execute(() -> new FileViewer(workspace, file, true));
            waitForStatus(viewer, CHANGED_STATUS);
            assertTrue(
                    diffButton(viewer).isSelected(),
                    "filtered tree opens the file viewer in diff mode");
            assertTrue(
                    !sourceButton(viewer).isSelected(),
                    "source mode should not be selected for a filtered open");
            assertTrue(card(viewer, 1).isVisible(), "filtered open should display the diff card");
            assertTrue(!card(viewer, 0).isVisible(), "filtered open should hide the source card");
        } finally {
            delete(workspace);
        }
    }

    @Test
    void opensNewFileInRepositoryWithoutCommits() throws IOException, InterruptedException {
        final Path workspace = Files.createTempDirectory("file-viewer-unborn-test");
        TestGitRepository.run(workspace, "git init -q -b master");
        final Path file = workspace.resolve("new-file.txt");
        Files.writeString(file, "first file\n");
        try {
            final FileViewer viewer =
                    GuiActionRunner.execute(() -> new FileViewer(workspace, file, false));
            waitForStatus(viewer, CHANGED_STATUS);
            assertEquals(
                    "first file\n",
                    source(viewer).getText(),
                    "new files should open even when the repository has no commits");
            assertTrue(
                    diff(viewer).getText().contains("new-file.txt"),
                    "the diff should show the new file as an addition");
        } finally {
            delete(workspace);
        }
    }

    @Test
    void reportsBinaryFile() throws IOException, InterruptedException {
        final Path workspace = Files.createTempDirectory("file-viewer-binary-test");
        TestGitRepository.initialize(workspace);
        final Path file = workspace.resolve("data.bin");
        Files.write(file, new byte[] {1, 0, 2});
        try {
            final FileViewer viewer =
                    GuiActionRunner.execute(() -> new FileViewer(workspace, file, false));
            waitForStatus(viewer, "Binary");
            assertEquals(
                    "Binary file cannot be displayed.",
                    source(viewer).getText(),
                    "binary files should show a readable message");
        } finally {
            delete(workspace);
        }
    }

    @Test
    void searchesCurrentFileWithoutChangingItsContents() throws IOException, InterruptedException {
        final Path workspace = Files.createTempDirectory("file-viewer-search-test");
        TestGitRepository.initialize(workspace);
        final Path file = workspace.resolve(TRACKED_FILE);
        Files.writeString(file, "Alpha\nalpha\nbeta\n");
        try {
            final FileViewer viewer =
                    GuiActionRunner.execute(() -> new FileViewer(workspace, file, false));
            waitForStatus(viewer, CHANGED_STATUS);
            final SearchInput search = GuiActionRunner.execute(() -> searchInput(viewer));
            assertTrue(
                    GuiActionRunner.execute(() -> searchButton(viewer).isVisible()),
                    "search icon should be visible initially");
            assertTrue(
                    GuiActionRunner.execute(() -> !searchInput(viewer).isVisible()),
                    "search box should be hidden initially");
            GuiActionRunner.execute((GuiActionRunnable) () -> searchButton(viewer).doClick());
            assertTrue(
                    GuiActionRunner.execute(() -> !searchButton(viewer).isVisible()),
                    "search icon should be hidden while searching");
            assertTrue(
                    GuiActionRunner.execute(() -> searchInput(viewer).isVisible()),
                    "search box should be visible while searching");
            assertEquals("(0/0)", searchCount(viewer).getText(), "empty match count should show");
            GuiActionRunner.execute(() -> search.setText("ALPHA"));
            waitForSelectedText(viewer, "Alpha");
            assertEquals("(1/2)", searchCount(viewer).getText(), "match count should be visible");
            assertEquals(
                    "Alpha", source(viewer).getSelectedText(), "first match should be selected");
            final JButton next = GuiActionRunner.execute(() -> nextButton(viewer));
            GuiActionRunner.execute((GuiActionRunnable) next::doClick);
            assertEquals(
                    "alpha", source(viewer).getSelectedText(), "next match should be selected");
            assertEquals("(2/2)", searchCount(viewer).getText(), "match count should advance");
            assertEquals(
                    "Alpha\nalpha\nbeta\n",
                    source(viewer).getText(),
                    "search should not change file contents");
        } finally {
            delete(workspace);
        }
    }

    private static RSyntaxTextArea source(final FileViewer viewer) {
        return (RSyntaxTextArea)
                ((JScrollPane) ((java.awt.Container) viewer.getComponent(1)).getComponent(0))
                        .getViewport()
                        .getView();
    }

    private static RSyntaxTextArea diff(final FileViewer viewer) {
        return (RSyntaxTextArea)
                ((JScrollPane) ((java.awt.Container) viewer.getComponent(1)).getComponent(1))
                        .getViewport()
                        .getView();
    }

    private static JScrollPane card(final FileViewer viewer, final int index) {
        return (JScrollPane) ((java.awt.Container) viewer.getComponent(1)).getComponent(index);
    }

    private static void waitForStatus(final FileViewer viewer, final String expected)
            throws InterruptedException {
        SwingTestSupport.await(
                () -> status(viewer).getText().equals(expected),
                "file viewer status did not render: " + expected);
    }

    private static JLabel status(final FileViewer viewer) {
        final java.awt.Container controls =
                (java.awt.Container) ((java.awt.Container) viewer.getComponent(0)).getComponent(1);
        return (JLabel) controls.getComponent(2);
    }

    private static SearchInput searchInput(final FileViewer viewer) {
        final java.awt.Container controls =
                (java.awt.Container) ((java.awt.Container) viewer.getComponent(0)).getComponent(1);
        return (SearchInput) ((java.awt.Container) controls.getComponent(1)).getComponent(1);
    }

    private static JButton searchButton(final FileViewer viewer) {
        final java.awt.Container controls =
                (java.awt.Container) ((java.awt.Container) viewer.getComponent(0)).getComponent(1);
        return (JButton) ((java.awt.Container) controls.getComponent(1)).getComponent(0);
    }

    private static JLabel searchCount(final FileViewer viewer) {
        final java.awt.Container controls =
                (java.awt.Container) ((java.awt.Container) viewer.getComponent(0)).getComponent(1);
        return (JLabel) ((java.awt.Container) controls.getComponent(1)).getComponent(2);
    }

    private static void waitForSelectedText(final FileViewer viewer, final String expected)
            throws InterruptedException {
        SwingTestSupport.await(
                () -> expected.equals(source(viewer).getSelectedText()),
                "file search selection did not render: " + expected);
    }

    private static double contrastRatio(
            final java.awt.Color foreground, final java.awt.Color background) {
        final double foregroundLuminance = luminance(foreground);
        final double backgroundLuminance = luminance(background);
        return (Math.max(foregroundLuminance, backgroundLuminance) + 0.05d)
                / (Math.min(foregroundLuminance, backgroundLuminance) + 0.05d);
    }

    private static double luminance(final java.awt.Color color) {
        return 0.2126d * channel(color.getRed())
                + 0.7152d * channel(color.getGreen())
                + 0.0722d * channel(color.getBlue());
    }

    private static double channel(final int value) {
        final double normalized = value / 255d;
        return normalized <= 0.039_28d
                ? normalized / 12.92d
                : Math.pow((normalized + 0.055d) / 1.055d, 2.4d);
    }

    private static JButton nextButton(final FileViewer viewer) {
        final java.awt.Container controls =
                (java.awt.Container) ((java.awt.Container) viewer.getComponent(0)).getComponent(1);
        return (JButton) ((java.awt.Container) controls.getComponent(1)).getComponent(4);
    }

    private static javax.swing.JToggleButton sourceButton(final FileViewer viewer) {
        return modeButton(viewer, "File");
    }

    private static javax.swing.JToggleButton diffButton(final FileViewer viewer) {
        return modeButton(viewer, "Diff");
    }

    private static javax.swing.JToggleButton modeButton(
            final FileViewer viewer, final String accessibleName) {
        final java.awt.Container controls =
                (java.awt.Container) ((java.awt.Container) viewer.getComponent(0)).getComponent(1);
        final java.awt.Container modes = (java.awt.Container) controls.getComponent(0);
        for (final java.awt.Component component : modes.getComponents()) {
            if (component instanceof javax.swing.JToggleButton button
                    && accessibleName.equals(button.getAccessibleContext().getAccessibleName())) {
                return button;
            }
        }
        throw new AssertionError("mode button not found: " + accessibleName);
    }

    private static void delete(final Path workspace) throws IOException {
        try (var paths = Files.walk(workspace)) {
            paths.sorted(Comparator.reverseOrder()).forEach(FileViewerUiTest::deletePath);
        }
    }

    private static void deletePath(final Path path) {
        try {
            Files.deleteIfExists(path);
        } catch (IOException failure) {
            throw new IllegalStateException(failure);
        }
    }
}
