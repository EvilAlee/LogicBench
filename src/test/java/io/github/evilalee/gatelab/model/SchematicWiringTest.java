package io.github.evilalee.gatelab.model;

import io.github.evilalee.gatelab.io.GateLibrary;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SchematicWiringTest {
    @Test
    void addRemoveAndDuplicateSuppressionUseSchematicMutationMethods() {
        Schematic schematic = new Schematic(GateLibrary.load().all());
        WireSegment wire = new WireSegment(0, 0, 20, 0);

        assertFalse(schematic.addWire(10, 10, 10, 10),
                "zero-length gestures are ignored");
        assertTrue(schematic.addWire(wire));
        assertFalse(schematic.addWire(new WireSegment(20, 0, 0, 0)),
                "reversed endpoints normalize to the same exact segment");
        assertEquals(List.of(wire), schematic.wires());
        assertTrue(schematic.removeWire(wire));
        assertFalse(schematic.removeWire(wire));
        assertTrue(schematic.wires().isEmpty());
    }

    @Test
    void hitTestingUsesDistanceAndMarqueeIntersection() {
        Schematic schematic = new Schematic(GateLibrary.load().all());
        WireSegment horizontal = new WireSegment(0, 20, 40, 20);
        WireSegment vertical = new WireSegment(40, 20, 40, 50);
        schematic.addWire(horizontal);
        schematic.addWire(vertical);

        assertEquals(horizontal, schematic.wireAt(15, 23, 3).orElseThrow());
        assertTrue(schematic.wireAt(15, 24, 3).isEmpty());
        assertEquals(List.of(horizontal), schematic.wiresIntersecting(
                new GateGeometry.Bounds(10, 19, 10, 2)));
        assertEquals(List.of(horizontal, vertical), schematic.wiresIntersecting(
                new GateGeometry.Bounds(39, 19, 2, 2)));
    }

    @Test
    void movingAComponentDoesNotMoveItsAttachedWire() {
        Schematic schematic = new Schematic(GateLibrary.load().all());
        PlacedComponent component = schematic.add("input", 100, 100, Facing.EAST);
        WireSegment attached = new WireSegment(100, 100, 120, 100);
        schematic.addWire(attached);

        schematic.move(component.id(), 200, 200);

        assertEquals(attached, schematic.wires().getFirst());
    }

    @Test
    void movingSelectedWiresTranslatesOnlyThoseWiresAndKeepsGridAlignment() {
        Schematic schematic = new Schematic(GateLibrary.load().all());
        WireSegment selected = new WireSegment(0, 0, 20, 0);
        WireSegment untouched = new WireSegment(40, 0, 40, 20);
        schematic.addWire(selected);
        schematic.addWire(untouched);

        List<WireSegment> moved = schematic.moveWires(List.of(selected), 10, 20);

        assertEquals(List.of(new WireSegment(10, 20, 30, 20)), moved);
        assertEquals(List.of(untouched, new WireSegment(10, 20, 30, 20)),
                schematic.wires());
        assertTrue(schematic.wires().contains(untouched));
    }

    @Test
    void addWireCoalescesOverlappingAndContainedCollinearSegmentsWithoutMergingOrthogonalJunctions() {
        Schematic schematic = new Schematic(GateLibrary.load().all());
        assertTrue(schematic.addWire(0, 20, 40, 20));
        assertFalse(schematic.addWire(10, 20, 30, 20),
                "segment strictly contained in existing span must not create a duplicate wire");
        assertEquals(List.of(new WireSegment(0, 20, 40, 20)), schematic.wires());

        assertTrue(schematic.addWire(20, 20, 60, 20),
                "partially overlapping collinear segment must coalesce into single span");
        assertEquals(List.of(new WireSegment(0, 20, 60, 20)), schematic.wires());

        WireSegment verticalTap = new WireSegment(30, 20, 30, 50);
        assertTrue(schematic.addWire(verticalTap));
        assertEquals(List.of(new WireSegment(0, 20, 60, 20), verticalTap), schematic.wires());
    }

    @Test
    void addCoalescedWireMergesAbuttingCollinearSegmentsIntoOneSpan() {
        Schematic schematic = new Schematic(GateLibrary.load().all());
        assertTrue(schematic.addCoalescedWire(0, 10, 30, 10));
        assertTrue(schematic.addCoalescedWire(30, 10, 70, 10));
        assertEquals(List.of(new WireSegment(0, 10, 70, 10)), schematic.wires());

        assertTrue(schematic.addCoalescedWire(100, 10, 130, 10));
        assertTrue(schematic.addCoalescedWire(70, 10, 100, 10),
                "bridging two collinear spans must coalesce all three into one continuous wire");
        assertEquals(List.of(new WireSegment(0, 10, 130, 10)), schematic.wires());
    }

    @Test
    void isOutputTappedRecognizesComponentInstanceAndDisplayInputs() {
        List<GateDef> gates = GateLibrary.load().all();
        Schematic internal = new Schematic(gates);
        internal.add(new PlacedComponent("in-a", "input", 0, 0, Facing.EAST, java.util.Map.of(), "A"));
        internal.add(new PlacedComponent("out-y", "output", 120, 0, Facing.EAST, java.util.Map.of(), "Y"));
        ComponentDefinition subcircuit = ComponentDefinition.fromCircuit(
                "BUF_BOX", "Buffer box", "Custom", "Y", internal);

        Schematic schematic = new Schematic(gates);
        PlacedComponent out = schematic.add("output", 100, 100, Facing.EAST);
        Connectivity.PinPosition outPin = schematic.pinPositions().stream()
                .filter(pin -> pin.componentId().equals(out.id()))
                .findFirst().orElseThrow();
        assertFalse(schematic.isOutputTapped(out.id()));

        ComponentInstance instance = schematic.addInstance(subcircuit, 220, 100, Facing.EAST);
        Connectivity.PinPosition instanceIn = instance.pinPositions(subcircuit).stream()
                .filter(pin -> pin.pinId().equals("A"))
                .findFirst().orElseThrow();
        schematic.addWire(outPin.x(), outPin.y(), instanceIn.x(), outPin.y());
        if (outPin.y() != instanceIn.y()) {
            schematic.addWire(instanceIn.x(), outPin.y(), instanceIn.x(), instanceIn.y());
        }
        assertTrue(schematic.isOutputTapped(out.id()),
                "Output pin feeding a ComponentInstance IN port must be reported as tapped");

        Schematic displaySchematic = new Schematic(gates);
        PlacedComponent outForDisplay = displaySchematic.add("output", 100, 100, Facing.EAST);
        Connectivity.PinPosition outForDisplayPin = displaySchematic.pinPositions().stream()
                .filter(pin -> pin.componentId().equals(outForDisplay.id()))
                .findFirst().orElseThrow();
        PlacedComponent seg7 = displaySchematic.add("seg7", 240, 120, Facing.EAST);
        Connectivity.PinPosition segA = displaySchematic.pinPositions().stream()
                .filter(pin -> pin.componentId().equals(seg7.id()) && pin.pinId().equals("in0"))
                .findFirst().orElseThrow();
        displaySchematic.addWire(outForDisplayPin.x(), outForDisplayPin.y(), segA.x(), outForDisplayPin.y());
        if (outForDisplayPin.y() != segA.y()) {
            displaySchematic.addWire(segA.x(), outForDisplayPin.y(), segA.x(), segA.y());
        }
        assertTrue(displaySchematic.isOutputTapped(outForDisplay.id()),
                "Output pin feeding a 7-segment display input must be reported as tapped");
    }
}
