package io.github.evilalee.gatelab.model;

import io.github.evilalee.gatelab.io.GateLibrary;
import io.github.evilalee.gatelab.io.SchematicJson;
import io.github.evilalee.gatelab.sim.SchematicCompiler;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class SchematicComponentInstanceSelectionTest {
    private static final List<GateDef> GATES = GateLibrary.load().all();

    private record Fixture(
            Schematic schematic,
            ComponentDefinition definition,
            ComponentInstance instance,
            String sourceId,
            String probeId,
            List<WireSegment> originalWires) {
    }

    @Test
    void instanceHitAndMarqueeUseItsBodyBoundsAndRejectOutsidePoints() {
        Schematic schematic = new Schematic(GATES);
        ComponentDefinition definition = passThroughDefinition();
        ComponentInstance instance = schematic.addInstance(
                definition, "U1", 200, 300, Facing.EAST);
        GateGeometry.Bounds bounds = instance.bounds(definition);

        assertEquals(new GateGeometry.Bounds(200, 300, 100, 40), bounds);
        assertEquals(instance, schematic.componentInstanceAt(250, 320).orElseThrow());
        assertTrue(schematic.componentInstanceAt(301, 320).isEmpty());
        assertEquals(List.of(instance), schematic.componentInstancesIntersecting(
                new GateGeometry.Bounds(250, 310, 20, 20)));
        assertTrue(schematic.componentInstancesIntersecting(
                new GateGeometry.Bounds(310, 310, 20, 20)).isEmpty());
    }

    @Test
    void deletingInstanceRemovesAttachedNetsAndUndoRedoRestoresThemTogether() {
        Fixture fixture = connectedFixture();
        Schematic schematic = fixture.schematic();
        SchematicHistory history = new SchematicHistory();
        assertEquals(2, schematic.wires().size());

        history.begin(schematic);
        assertTrue(schematic.remove(fixture.instance().id()));
        assertTrue(history.commit(schematic));
        assertTrue(schematic.componentInstances().isEmpty());
        assertTrue(schematic.wires().isEmpty());

        assertTrue(history.undo(schematic));
        assertEquals(List.of(fixture.instance()), schematic.componentInstances());
        assertEquals(fixture.originalWires(), schematic.wires());

        assertTrue(history.redo(schematic));
        assertTrue(schematic.componentInstances().isEmpty());
        assertTrue(schematic.wires().isEmpty());
    }

    @Test
    void movingAndRotatingInstanceFollowsPinsAndKeepsFlattenedSimulationStable() {
        Fixture fixture = connectedFixture();
        Schematic schematic = fixture.schematic();
        schematic.setInputValue(fixture.sourceId(), true);
        assertOutputHigh(schematic, fixture.probeId());

        ComponentInstance beforeMove = schematic.componentInstances().getFirst();
        List<Connectivity.PinPosition> originalPins = beforeMove.pinPositions(
                fixture.definition());
        List<WireSegment> originalWires = schematic.wires();
        SchematicHistory history = new SchematicHistory();

        history.begin(schematic);
        Schematic.MoveResult move = schematic.moveSelection(
                List.of(beforeMove.id()), List.of(), 20, 20);
        assertTrue(move.linksFollowed());
        assertTrue(history.commit(schematic));
        ComponentInstance moved = schematic.componentInstances().getFirst();
        assertEquals(beforeMove.x() + 20, moved.x());
        assertEquals(beforeMove.y() + 20, moved.y());
        assertNotEquals(originalPins,
                moved.pinPositions(schematic.componentDefinitionFor(moved)));
        assertNotEquals(originalWires, schematic.wires());
        assertOutputHigh(schematic, fixture.probeId());

        history.begin(schematic);
        assertTrue(schematic.setFacing(List.of(moved.id()), Facing.SOUTH));
        assertTrue(history.commit(schematic));
        ComponentInstance rotated = schematic.componentInstances().getFirst();
        assertEquals(Facing.SOUTH, rotated.rotation());
        assertNotEquals(moved.pinPositions(fixture.definition()),
                rotated.pinPositions(fixture.definition()));
        assertOutputHigh(schematic, fixture.probeId());

        assertTrue(history.undo(schematic));
        ComponentInstance restored = schematic.componentInstances().getFirst();
        assertEquals(Facing.EAST, restored.rotation());
        assertEquals(moved.pinPositions(fixture.definition()),
                restored.pinPositions(fixture.definition()));
        assertOutputHigh(schematic, fixture.probeId());

        assertTrue(history.undo(schematic));
        ComponentInstance original = schematic.componentInstances().getFirst();
        assertEquals(beforeMove, original);
        assertEquals(originalWires, schematic.wires());
        assertOutputHigh(schematic, fixture.probeId());
    }

    @Test
    void deletingOneInstanceOnSharedNetPreservesRemainingBusAndPrunesDanglingBranch() {
        ComponentDefinition definition = passThroughDefinition();
        Schematic schematic = new Schematic(GATES);
        ComponentInstance keep = schematic.addInstance(definition, "KEEP", 300, 200, Facing.EAST);
        ComponentInstance drop = schematic.addInstance(definition, "DROP", 300, 340, Facing.EAST);

        ComponentInstance.PinGeometry keepIn = keep.geometry(definition).pins().stream()
                .filter(pin -> pin.name().equals("A")).findFirst().orElseThrow();
        ComponentInstance.PinGeometry keepOut = keep.geometry(definition).pins().stream()
                .filter(pin -> pin.name().equals("Y")).findFirst().orElseThrow();
        ComponentInstance.PinGeometry dropIn = drop.geometry(definition).pins().stream()
                .filter(pin -> pin.name().equals("A")).findFirst().orElseThrow();

        int sourceX = keepIn.x() - 80;
        int tapX = keepIn.x() - 40;
        int probeX = keepOut.x() + 40;
        addInputAt(schematic, "shared-src", sourceX, keepIn.y());
        addOutputAt(schematic, "keep-probe", probeX, keepOut.y());
        schematic.setInputValue("shared-src", true);

        // Unsplit horizontal trunk from shared-src -> keepIn, plus L-branch at tapX -> dropIn.
        WireSegment trunk = new WireSegment(sourceX, keepIn.y(), keepIn.x(), keepIn.y());
        WireSegment branchDown = new WireSegment(tapX, keepIn.y(), tapX, dropIn.y());
        WireSegment branchIn = new WireSegment(tapX, dropIn.y(), dropIn.x(), dropIn.y());
        WireSegment outWire = new WireSegment(keepOut.x(), keepOut.y(), probeX, keepOut.y());
        schematic.addWire(trunk);
        schematic.addWire(branchDown);
        schematic.addWire(branchIn);
        schematic.addWire(outWire);
        assertOutputHigh(schematic, "keep-probe");

        assertTrue(schematic.remove(drop.id()));

        assertEquals(List.of(keep), schematic.componentInstances());
        assertTrue(schematic.wires().contains(trunk),
                "shared trunk between source and surviving instance must remain");
        assertTrue(schematic.wires().contains(outWire));
        assertFalse(schematic.wires().contains(branchDown),
                "dangling vertical branch to deleted instance must be pruned");
        assertFalse(schematic.wires().contains(branchIn),
                "dangling horizontal branch to deleted instance must be pruned");
        assertOutputHigh(schematic, "keep-probe");
    }

    @Test
    void deletingLastInstancePrunesOrphanedDefinitionWhilePreservingUndoAndJsonFiltering() {
        ComponentDefinition firstDef = passThroughDefinition();
        Schematic secondInternal = new Schematic(GATES);
        secondInternal.add(new PlacedComponent(
                "in-B", "input", 100, 100, Facing.EAST, Map.of(), "B"));
        secondInternal.add(new PlacedComponent(
                "out-Z", "output", 260, 100, Facing.EAST, Map.of(), "Z"));
        Connectivity.PinPosition inB = pin(secondInternal, "in-B", "out");
        Connectivity.PinPosition outZ = pin(secondInternal, "out-Z", "in0");
        secondInternal.addWire(new WireSegment(inB.x(), inB.y(), outZ.x(), outZ.y()));
        ComponentDefinition secondDef = ComponentDefinition.fromCircuit(
                "OtherPass", "Second pass-through", "Test", "Z", secondInternal);

        Schematic schematic = new Schematic(GATES);
        ComponentInstance first = schematic.addInstance(firstDef, "U_FIRST", 200, 200, Facing.EAST);
        ComponentInstance second = schematic.addInstance(secondDef, "U_SECOND", 200, 340, Facing.EAST);
        SchematicHistory history = new SchematicHistory();

        history.begin(schematic);
        assertTrue(schematic.remove(first.id()));
        assertTrue(history.commit(schematic));

        assertFalse(schematic.componentDefinitions().containsKey(firstDef.name()),
                "orphaned component definition must be pruned when its last instance is removed");
        assertTrue(schematic.componentDefinitions().containsKey(secondDef.name()));
        String json = SchematicJson.toJson(schematic);
        assertFalse(json.contains(firstDef.name()));
        assertTrue(json.contains(secondDef.name()));
        assertEquals(List.of(second), schematic.componentInstances());

        assertTrue(history.undo(schematic));
        assertTrue(schematic.componentDefinitions().containsKey(firstDef.name()));
        assertEquals(2, schematic.componentInstances().size());
    }

    private static Fixture connectedFixture() {
        ComponentDefinition definition = passThroughDefinition();
        Schematic schematic = new Schematic(GATES);
        ComponentInstance instance = schematic.addInstance(
                definition, "U1", 500, 200, Facing.EAST);
        ComponentInstance.PinGeometry inputPin = instance.geometry(definition).pins().stream()
                .filter(pin -> pin.name().equals("A")).findFirst().orElseThrow();
        ComponentInstance.PinGeometry outputPin = instance.geometry(definition).pins().stream()
                .filter(pin -> pin.name().equals("Y")).findFirst().orElseThrow();

        int sourcePinX = inputPin.x() - 40;
        int probePinX = outputPin.x() + 40;
        addInputAt(schematic, "source", sourcePinX, inputPin.y());
        addOutputAt(schematic, "probe", probePinX, outputPin.y());
        schematic.addWire(new WireSegment(
                sourcePinX, inputPin.y(), inputPin.x(), inputPin.y()));
        schematic.addWire(new WireSegment(
                outputPin.x(), outputPin.y(), probePinX, outputPin.y()));
        return new Fixture(schematic, definition, instance, "source", "probe",
                schematic.wires());
    }

    private static ComponentDefinition passThroughDefinition() {
        Schematic internal = new Schematic(GATES);
        internal.add(new PlacedComponent(
                "input-A", "input", 100, 100, Facing.EAST, Map.of(), "A"));
        Connectivity.PinPosition inputPin = pin(internal, "input-A", "out");
        GateGeometry.Offset outputOffset =
                GateGeometry.inputOffsets(gate("output"), Facing.EAST).getFirst();
        internal.add(new PlacedComponent(
                "output-Y", "output",
                400 - outputOffset.x(), inputPin.y() - outputOffset.y(),
                Facing.EAST, Map.of(), "Y"));
        Connectivity.PinPosition outputPin = pin(internal, "output-Y", "in0");
        internal.addWire(new WireSegment(
                inputPin.x(), inputPin.y(), outputPin.x(), outputPin.y()));
        return ComponentDefinition.fromCircuit(
                "SelectablePass", "Pass-through selection test", "Test", "Y", internal);
    }

    private static void addInputAt(Schematic schematic, String id, int pinX, int pinY) {
        GateGeometry.Offset offset = GateGeometry.outputOffset(gate("input"), Facing.EAST);
        schematic.add(new PlacedComponent(
                id, "input", pinX - offset.x(), pinY - offset.y(),
                Facing.EAST, Map.of(), "SOURCE"));
    }

    private static void addOutputAt(Schematic schematic, String id, int pinX, int pinY) {
        GateGeometry.Offset offset =
                GateGeometry.inputOffsets(gate("output"), Facing.EAST).getFirst();
        schematic.add(new PlacedComponent(
                id, "output", pinX - offset.x(), pinY - offset.y(),
                Facing.EAST, Map.of(), "RESULT"));
    }

    private static Connectivity.PinPosition pin(
            Schematic schematic, String componentId, String pinId) {
        return schematic.pinPositions().stream()
                .filter(candidate -> candidate.componentId().equals(componentId)
                        && candidate.pinId().equals(pinId))
                .findFirst().orElseThrow();
    }

    private static GateDef gate(String family) {
        return GATES.stream().filter(definition -> definition.family().equals(family))
                .findFirst().orElseThrow();
    }

    private static void assertOutputHigh(Schematic schematic, String outputId) {
        assertEquals(Value.ONE, SchematicCompiler.compileAndSettle(schematic)
                .outputValues().get(outputId));
    }
}
