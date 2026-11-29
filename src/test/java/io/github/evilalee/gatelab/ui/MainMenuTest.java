package io.github.evilalee.gatelab.ui;

import org.junit.jupiter.api.Test;

import javax.swing.JCheckBoxMenuItem;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import java.awt.Component;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MainMenuTest {
    @Test
    void simulateMenuEnablesTickOnceAndExposesTicksEnabledCheckbox() {
        CanvasPanel canvas = new CanvasPanel();
        JMenu simulate = Main.createSimulateMenu(canvas);
        JMenuItem tickOnce = null;
        JCheckBoxMenuItem ticksEnabled = null;
        JMenuItem reset = null;
        for (Component item : simulate.getMenuComponents()) {
            if (item instanceof JCheckBoxMenuItem checkbox
                    && "Ticks Enabled".equals(checkbox.getText())) {
                ticksEnabled = checkbox;
            } else if (item instanceof JMenuItem tickItem
                    && "Tick Once".equals(tickItem.getText())) {
                tickOnce = tickItem;
            } else if (item instanceof JMenuItem resetItem
                    && "Reset".equals(resetItem.getText())) {
                reset = resetItem;
            }
        }

        assertNotNull(tickOnce);
        assertTrue(tickOnce.isEnabled());
        assertNotNull(ticksEnabled);
        assertNotNull(reset);

        tickOnce.doClick();
        assertTrue(canvas.simulationStatusText().contains("Step 1"));
        assertTrue(canvas.simulationStatusText().contains("cycle 0.5"));
        reset.doClick();
        assertEquals("Step 0, cycle 0", canvas.simulationStatusText());
    }

    @Test
    void waveformVisibilityCheckboxStartsUncheckedAndReportsVisibilityChanges() {
        CanvasPanel canvas = new CanvasPanel();
        List<Boolean> visibilityChanges = new ArrayList<>();
        JMenu view = Main.createViewMenu(canvas, visibilityChanges::add);

        JCheckBoxMenuItem showWaveforms = null;
        for (Component item : view.getMenuComponents()) {
            if (item instanceof JCheckBoxMenuItem checkbox
                    && "Show waveforms".equals(checkbox.getText())) {
                showWaveforms = checkbox;
                break;
            }
        }

        assertNotNull(showWaveforms);
        assertEquals(false, showWaveforms.isSelected());
        showWaveforms.doClick();
        assertEquals(true, showWaveforms.isSelected());
        showWaveforms.doClick();
        assertEquals(false, showWaveforms.isSelected());
        assertEquals(List.of(true, false), visibilityChanges);
    }

    @Test
    void circuitMenuContainsEditAsExpressionsAction() {
        JMenuBar menuBar = Main.createMenuBar(new CanvasPanel());
        JMenu circuit = null;
        for (int index = 0; index < menuBar.getMenuCount(); index++) {
            JMenu candidate = menuBar.getMenu(index);
            if (candidate != null && "Circuit".equals(candidate.getText())) {
                circuit = candidate;
                break;
            }
        }
        assertNotNull(circuit);
        boolean found = false;
        for (Component item : circuit.getMenuComponents()) {
            if (item instanceof JMenuItem menuItem
                    && "Edit as expressions...".equals(menuItem.getText())) {
                found = true;
                break;
            }
        }
        assertTrue(found, "Circuit must expose Edit as expressions");
    }

    @Test
    void startupMenuBarContainsShowGateNamesUnderView() {
        // createMenuBar is the same builder used by Main.createFrame during startup.
        JMenuBar menuBar = Main.createMenuBar(new CanvasPanel());
        JMenu view = null;
        for (int index = 0; index < menuBar.getMenuCount(); index++) {
            JMenu candidate = menuBar.getMenu(index);
            if (candidate != null && "View".equals(candidate.getText())) {
                view = candidate;
                break;
            }
        }

        assertNotNull(view, "the application menu bar must contain View");
        boolean found = false;
        for (Component item : view.getMenuComponents()) {
            if (item instanceof JCheckBoxMenuItem checkbox
                    && "Show gate names".equals(checkbox.getText())) {
                found = true;
                break;
            }
        }
        assertTrue(found, "View must contain the Show gate names checkbox");
    }

    @Test
    void fileMenuContainsExportVhdlAndWritesVhdlPlusTestbenchAtomically(
            @org.junit.jupiter.api.io.TempDir java.nio.file.Path temp) throws Exception {
        CanvasPanel canvas = new CanvasPanel();
        JMenuBar menuBar = Main.createMenuBar(canvas);
        JMenu file = menuBar.getMenu(0);
        assertNotNull(file);
        assertEquals("File", file.getText());
        boolean foundExport = false;
        for (Component item : file.getMenuComponents()) {
            if (item instanceof JMenuItem menuItem
                    && "Export VHDL...".equals(menuItem.getText())) {
                foundExport = true;
                break;
            }
        }
        assertTrue(foundExport, "File menu must expose Export VHDL...");

        var schematic = canvas.schematic();
        var inA = schematic.add("input", 0, 0, io.github.evilalee.gatelab.model.Facing.EAST);
        schematic.setLabel(inA.id(), "A");
        var notGate = schematic.add("not", 120, 0, io.github.evilalee.gatelab.model.Facing.EAST);
        var outY = schematic.add("output", 240, 0, io.github.evilalee.gatelab.model.Facing.EAST);
        schematic.setLabel(outY.id(), "Y");
        var pins = schematic.pinPositions();
        var aPin = pins.stream().filter(p -> p.componentId().equals(inA.id())).findFirst().orElseThrow();
        var notIn = pins.stream().filter(p -> p.componentId().equals(notGate.id()) && p.pinId().equals("in0")).findFirst().orElseThrow();
        var notOut = pins.stream().filter(p -> p.componentId().equals(notGate.id()) && p.pinId().equals("out")).findFirst().orElseThrow();
        var yPin = pins.stream().filter(p -> p.componentId().equals(outY.id())).findFirst().orElseThrow();
        if (aPin.x() != notIn.x()) {
            schematic.addWire(aPin.x(), aPin.y(), notIn.x(), aPin.y());
        }
        if (aPin.y() != notIn.y()) {
            schematic.addWire(notIn.x(), aPin.y(), notIn.x(), notIn.y());
        }
        if (notOut.x() != yPin.x()) {
            schematic.addWire(notOut.x(), notOut.y(), yPin.x(), notOut.y());
        }
        if (notOut.y() != yPin.y()) {
            schematic.addWire(yPin.x(), notOut.y(), yPin.x(), yPin.y());
        }

        java.nio.file.Path vhdPath = temp.resolve("inverter.vhd");
        var exported = Main.writeVhdlExport(schematic, "inverter.lbc", vhdPath, true);
        assertTrue(exported.hasTestbench());
        assertTrue(java.nio.file.Files.isRegularFile(vhdPath));
        assertTrue(java.nio.file.Files.isRegularFile(Main.companionTestbenchPath(vhdPath)));
        assertTrue(java.nio.file.Files.readString(vhdPath).contains("entity inverter is"));
    }

    @Test
    void startupNoticeFormattingAndUncaughtExceptionHandlerBehaveCleanly() {
        String formatted = Main.formatStartupLibraryNotices(List.of("First issue", "Second issue"));
        assertFalse(formatted.contains("\\n"), "startup notices must not contain literal \\n");
        assertTrue(formatted.contains(System.lineSeparator()));

        Thread.UncaughtExceptionHandler previous = Thread.getDefaultUncaughtExceptionHandler();
        try {
            Main.installUncaughtExceptionHandler();
            assertNotNull(Thread.getDefaultUncaughtExceptionHandler());
            Main.handleUncaughtThrowable(
                    Thread.currentThread(), new IllegalStateException("synthetic test failure"));
        } finally {
            Thread.setDefaultUncaughtExceptionHandler(previous);
        }
    }

    @Test
    void cancelledNewOrFailedOpenPreservesRunningClockWhileConfirmedReplaceStopsIt(
            @org.junit.jupiter.api.io.TempDir java.nio.file.Path temp) throws Exception {
        CanvasPanel canvas = new CanvasPanel();
        Main.DocumentState document = new Main.DocumentState();
        JMenu simulate = Main.createSimulateMenu(canvas, document);
        JCheckBoxMenuItem ticksEnabled = null;
        for (Component item : simulate.getMenuComponents()) {
            if (item instanceof JCheckBoxMenuItem checkbox
                    && "Ticks Enabled".equals(checkbox.getText())) {
                ticksEnabled = checkbox;
                break;
            }
        }
        assertNotNull(ticksEnabled);
        ticksEnabled.doClick();
        assertTrue(document.isClockRunning());

        // Cancelling New must keep clock running.
        assertFalse(Main.createNew(null, canvas, document, () -> false));
        assertTrue(document.isClockRunning());

        // Corrupt .lbc open failure must keep clock running.
        java.nio.file.Path badFile = temp.resolve("corrupt.lbc");
        java.nio.file.Files.writeString(badFile, "{not valid json");
        assertFalse(Main.openFileInto(null, canvas, document, badFile, () -> true));
        assertTrue(document.isClockRunning());

        //Cancelling Open confirmation must also keep clock running.
        java.nio.file.Path validFile = temp.resolve("valid.lbc");
        document.setFile(validFile);
        assertTrue(Main.saveDocument(null, canvas, document));
        assertFalse(Main.openFileInto(null, canvas, document, validFile, () -> false));
        assertTrue(document.isClockRunning());

        // Confirming Open stops clock cleanly.
        assertTrue(Main.openFileInto(null, canvas, document, validFile, () -> true));
        assertFalse(document.isClockRunning());
        assertFalse(ticksEnabled.isSelected());
    }

    @Test
    void menuShortcutMaskSelectsMetaOnMacAndCtrlElsewhereInHeadlessMode() {
        assertEquals(java.awt.event.InputEvent.META_DOWN_MASK,
                Main.menuShortcutMask("Mac OS X", true));
        assertEquals(java.awt.event.InputEvent.META_DOWN_MASK,
                Main.menuShortcutMask("Darwin", true));
        assertEquals(java.awt.event.InputEvent.CTRL_DOWN_MASK,
                Main.menuShortcutMask("Linux", true));
        assertEquals(java.awt.event.InputEvent.CTRL_DOWN_MASK,
                Main.menuShortcutMask("Windows 11", true));
    }

    @Test
    void menuBarRemovesDisabledProjectPlaceholderAndEnablesWindowResetAndHelpAbout() {
        CanvasPanel canvas = new CanvasPanel();
        List<String> statuses = new ArrayList<>();
        canvas.setStatusMessageListener(statuses::add);
        JMenuBar menuBar = Main.createMenuBar(canvas);

        List<String> menuTitles = new ArrayList<>();
        JMenu windowMenu = null;
        JMenu helpMenu = null;
        for (int index = 0; index < menuBar.getMenuCount(); index++) {
            JMenu menu = menuBar.getMenu(index);
            if (menu == null) continue;
            menuTitles.add(menu.getText());
            if ("Window".equals(menu.getText())) windowMenu = menu;
            if ("Help".equals(menu.getText())) helpMenu = menu;
        }

        assertFalse(menuTitles.contains("Project"),
                "unfinished disabled Project placeholder menu must not appear");
        assertNotNull(windowMenu);
        assertNotNull(helpMenu);

        JMenuItem resetLayout = (JMenuItem) windowMenu.getMenuComponent(0);
        assertEquals("Reset Window Layout", resetLayout.getText());
        assertTrue(resetLayout.isEnabled());
        resetLayout.doClick();
        assertEquals("Window layout reset.", statuses.getLast());

        JMenuItem about = (JMenuItem) helpMenu.getMenuComponent(0);
        assertEquals("About LogicBench", about.getText());
        assertTrue(about.isEnabled());
        assertTrue(Main.formatAboutMessage().contains("LogicBench"));
        about.doClick();
        assertTrue(statuses.getLast().contains("LogicBench"));
    }
}
