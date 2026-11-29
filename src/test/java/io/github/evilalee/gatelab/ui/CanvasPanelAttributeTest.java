package io.github.evilalee.gatelab.ui;

import io.github.evilalee.gatelab.model.Facing;
import io.github.evilalee.gatelab.model.PlacedComponent;
import org.junit.jupiter.api.Test;

import java.awt.Point;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CanvasPanelAttributeTest {
    @Test
    void addModeToolAttributesUpdatePreviewPlacementAndAreRememberedPerFamily() {
        CanvasPanel canvas = new CanvasPanel();
        List<String> statuses = new ArrayList<>();
        canvas.setStatusMessageListener(statuses::add);

        canvas.enterAddMode("and");
        assertEquals("AND", canvas.attributePanelState().title());
        assertEquals(List.of("Facing", "Size", "Inputs"),
                canvas.attributePanelState().rows().stream()
                        .map(CanvasPanel.AttributeRow::label).toList());

        assertTrue(canvas.setSelectedAttribute("facing", "WEST"));
        assertEquals("West", canvas.attributePanelState().rows().getFirst().selected().label());
        assertFalse(canvas.setSelectedAttribute("size", "wide"));
        assertEquals("Not available", statuses.getLast());

        canvas.placeFromDrop("and", new Point(100, 100));
        PlacedComponent first = canvas.schematic().components().getFirst();
        assertEquals(Facing.WEST, first.facing());
        assertTrue(first.attributes().isEmpty());

        canvas.enterAddMode("and");
        assertEquals("West", canvas.attributePanelState().rows().getFirst().selected().label());
        assertTrue(canvas.setSelectedAttribute("facing", "SOUTH"));
        canvas.placeFromDrop("and", new Point(250, 100));

        PlacedComponent second = canvas.schematic().components().getLast();
        assertEquals(Facing.SOUTH, second.facing());
        assertEquals(Facing.WEST, first.facing(),
                "tool settings for a new placement must not mutate an existing component");
    }

    @Test
    void selectedComponentAttributeEditCreatesAnUndoableMutation() {
        CanvasPanel canvas = new CanvasPanel();
        canvas.placeFromDrop("and", new Point(100, 100));
        PlacedComponent placed = canvas.schematic().components().getFirst();

        CanvasPanel.AttributePanelState selected = canvas.attributePanelState();
        assertEquals("AND", selected.title());
        assertEquals(3, selected.rows().size());
        assertTrue(canvas.setSelectedAttribute("facing", "NORTH"));
        assertEquals(Facing.NORTH, canvas.schematic().components().getFirst().facing());
        assertTrue(canvas.canUndo());

        assertTrue(canvas.undo());
        assertEquals(Facing.EAST, canvas.schematic().components().getFirst().facing());
        assertEquals(placed.id(), canvas.schematic().components().getFirst().id());
    }

    @Test
    void selectedComponentInstanceExposesReadOnlyMetadataAndUndoableFacingAndLabelEdits() {
        CanvasPanel canvas = new CanvasPanel();
        var fa = canvas.componentLibrary().get("FA");
        canvas.placeFromDrop("component:FA", new Point(160, 140));

        var instance = canvas.schematic().componentInstances().getFirst();
        CanvasPanel.AttributePanelState state = canvas.attributePanelState();
        assertEquals("FA", state.title());
        assertEquals(List.of("Component", "Instance ID", "Package", "Ports", "Facing", "Name"),
                state.rows().stream().map(CanvasPanel.AttributeRow::label).toList());
        assertTrue(state.rows().get(0).options().isEmpty());
        assertTrue(state.rows().get(1).options().isEmpty());
        assertTrue(state.rows().get(2).options().isEmpty());
        assertTrue(state.rows().get(3).options().isEmpty());
        assertFalse(state.rows().get(4).options().isEmpty());
        assertEquals("name", state.rows().get(5).key());
        assertEquals(instance.id(), state.rows().get(1).selected().value());
        assertTrue(state.rows().get(3).selected().value().contains(
                fa.inputPorts().size() + " in"));

        assertTrue(canvas.setSelectedAttribute("facing", "SOUTH"));
        assertEquals(Facing.SOUTH,
                canvas.schematic().componentInstances().getFirst().rotation());
        assertTrue(canvas.setSelectedAttribute("name", "ADDER_0"));
        assertEquals("ADDER_0",
                canvas.schematic().componentInstances().getFirst().label());

        assertTrue(canvas.undo());
        assertEquals("", canvas.schematic().componentInstances().getFirst().label());
        assertTrue(canvas.undo());
        assertEquals(Facing.EAST,
                canvas.schematic().componentInstances().getFirst().rotation());
    }

    @Test
    void switchingModesOrReplacingSchematicClearsComponentAddModePreviewName() {
        CanvasPanel canvas = new CanvasPanel();

        canvas.enterComponentAddMode("FA");
        assertEquals("FA", canvas.previewComponentName());
        assertEquals("FA", canvas.attributePanelState().title());
        canvas.setEditMode();
        assertNull(canvas.previewComponentName());

        canvas.enterComponentAddMode("FA");
        assertEquals("FA", canvas.previewComponentName());
        canvas.setPokeMode();
        assertNull(canvas.previewComponentName());

        canvas.enterComponentAddMode("FA");
        assertEquals("FA", canvas.previewComponentName());
        canvas.replaceSchematic(new io.github.evilalee.gatelab.model.Schematic(
                io.github.evilalee.gatelab.io.GateLibrary.load().all()));
        assertNull(canvas.previewComponentName());
    }

    @Test
    void ioLabelSideRespectsSourceOppositeFacingAndSinkAlongFacingAcrossAllRotations() {
        var library = io.github.evilalee.gatelab.io.GateLibrary.load();
        var inputDef = library.all().stream()
                .filter(def -> def.family().equals("input"))
                .findFirst().orElseThrow();
        var vccDef = library.all().stream()
                .filter(def -> def.family().equals("vcc"))
                .findFirst().orElseThrow();
        var outputDef = library.all().stream()
                .filter(def -> def.family().equals("output"))
                .findFirst().orElseThrow();

        // Sources place label opposite their output pin direction (facing):
        assertEquals(Facing.WEST, CanvasPanel.labelSideForIo(
                new PlacedComponent("i1", "input", 0, 0, Facing.EAST), inputDef));
        assertEquals(Facing.EAST, CanvasPanel.labelSideForIo(
                new PlacedComponent("i2", "input", 0, 0, Facing.WEST), inputDef));
        assertEquals(Facing.NORTH, CanvasPanel.labelSideForIo(
                new PlacedComponent("v1", "vcc", 0, 0, Facing.SOUTH), vccDef));
        assertEquals(Facing.SOUTH, CanvasPanel.labelSideForIo(
                new PlacedComponent("v2", "vcc", 0, 0, Facing.NORTH), vccDef));

        // Sinks (output) have input pin at -facing, so label goes on facing side:
        assertEquals(Facing.EAST, CanvasPanel.labelSideForIo(
                new PlacedComponent("o1", "output", 0, 0, Facing.EAST), outputDef));
        assertEquals(Facing.WEST, CanvasPanel.labelSideForIo(
                new PlacedComponent("o2", "output", 0, 0, Facing.WEST), outputDef));
        assertEquals(Facing.NORTH, CanvasPanel.labelSideForIo(
                new PlacedComponent("o3", "output", 0, 0, Facing.NORTH), outputDef));
        assertEquals(Facing.SOUTH, CanvasPanel.labelSideForIo(
                new PlacedComponent("o4", "output", 0, 0, Facing.SOUTH), outputDef));
    }
}
