package io.github.evilalee.gatelab.synth.layout;

import io.github.evilalee.gatelab.model.Component;
import io.github.evilalee.gatelab.model.Facing;
import io.github.evilalee.gatelab.model.DisplayComponent;
import io.github.evilalee.gatelab.model.Connectivity;
import io.github.evilalee.gatelab.model.GateDef;
import io.github.evilalee.gatelab.model.InputPin;
import io.github.evilalee.gatelab.model.OutputProbe;
import io.github.evilalee.gatelab.model.PlacedComponent;
import io.github.evilalee.gatelab.model.Schematic;
import io.github.evilalee.gatelab.model.SchematicSnapshot;
import io.github.evilalee.gatelab.model.Value;
import io.github.evilalee.gatelab.sim.SchematicCompiler;
import io.github.evilalee.gatelab.sim.Simulator;
import io.github.evilalee.gatelab.synth.SchematicNetlistExtractor;
import io.github.evilalee.gatelab.synth.FeedbackCircuitExtractor;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/** Extracts, re-lays out and engine-verifies an existing schematic without Swing. */
public final class TidyCircuitService {
    public static final int MAX_EXHAUSTIVE_INPUTS = 12;

    public record TidyResult(
            Schematic schematic,
            int inputCount,
            int verificationRows,
            boolean equivalenceSkipped,
            boolean feedbackCircuit) {
        public TidyResult {
            Objects.requireNonNull(schematic, "schematic");
            if (inputCount < 0 || verificationRows < 0) {
                throw new IllegalArgumentException("verification counts must not be negative");
            }
            if (feedbackCircuit) {
                if (verificationRows != 0 || equivalenceSkipped) {
                    throw new IllegalArgumentException(
                            "feedback circuits do not run combinational equivalence");
                }
            } else if (equivalenceSkipped
                    != (verificationRows == 0 && inputCount > MAX_EXHAUSTIVE_INPUTS)) {
                throw new IllegalArgumentException("inconsistent equivalence status");
            }
        }

        public TidyResult(
                Schematic schematic, int inputCount,
                int verificationRows, boolean equivalenceSkipped) {
            this(schematic, inputCount, verificationRows, equivalenceSkipped, false);
        }

        public String verificationMessage() {
            if (feedbackCircuit) {
                return "Tidied. Feedback circuit: connections verified, behaviour not simulated. "
                        + "Gate output state restarted at X.";
            }
            return equivalenceSkipped
                    ? "Equivalence check skipped (" + inputCount
                            + " inputs exceeds the limit of " + MAX_EXHAUSTIVE_INPUTS + ")."
                    : "Equivalent for all " + verificationRows + " input combinations.";
        }
    }

    private TidyCircuitService() {
    }

    public static TidyResult tidy(Schematic original, Collection<GateDef> definitions) {
        Objects.requireNonNull(original, "original");
        if (!original.componentInstances().isEmpty()) {
            throw new IllegalArgumentException(
                    "Tidy circuit does not support component instances.");
        }
        List<GateDef> library = List.copyOf(Objects.requireNonNull(definitions, "definitions"));
        if (original.components().stream().noneMatch(component ->
                !component.typeId().equals("input")
                        && !component.typeId().equals("output")
                        && !component.typeId().equals("constant")
                        && !component.typeId().equals("vcc")
                        && !component.typeId().equals("gnd")
                        && !DisplayComponent.isDisplay(component.typeId()))) {
            throw new IllegalArgumentException("Tidy circuit is available when the schematic has a gate.");
        }

        if (FeedbackCircuitExtractor.hasFeedback(original)) {
            FeedbackCircuitExtractor.Extraction feedback =
                    FeedbackCircuitExtractor.extract(original).orElseThrow();
            return tidyFeedback(original, library, feedback);
        }

        SchematicNetlistExtractor.Extraction extraction =
                SchematicNetlistExtractor.extract(original);
        SchematicLayout.LayoutResult layout =
                new SchematicLayout(library).layout(extraction.netlist());
        Schematic tidied = preserveLabelsAndInputValues(
                original, extraction, layout, library);

        int inputCount = extraction.netlist().inputs().size();
        if (inputCount > MAX_EXHAUSTIVE_INPUTS) {
            return new TidyResult(tidied, inputCount, 0, true);
        }

        verifyEquivalent(original, tidied, extraction, layout, library);
        return new TidyResult(tidied, inputCount, 1 << inputCount, false);
    }

    private static TidyResult tidyFeedback(
            Schematic original,
            List<GateDef> definitions,
            FeedbackCircuitExtractor.Extraction extraction) {
        SchematicLayout.LayoutResult layout =
                new SchematicLayout(definitions).layoutFeedback(extraction);
        Map<String, PlacedComponent> oldById = new HashMap<>();
        for (PlacedComponent component : original.components()) {
            oldById.put(component.id(), component);
        }

        Map<String, String> newToOldIds = new LinkedHashMap<>();
        Map<String, String> labelsByNewId = new HashMap<>();
        extraction.inputComponentIds().forEach((signal, oldId) -> {
            String newId = layout.inputComponentIds().get(signal);
            newToOldIds.put(newId, oldId);
            labelsByNewId.put(newId, oldById.get(oldId).label());
        });
        extraction.clockComponentIds().forEach((signal, oldId) -> {
            String newId = layout.clockComponentIds().get(signal);
            newToOldIds.put(newId, oldId);
            labelsByNewId.put(newId, oldById.get(oldId).label());
        });
        Map<String, String> projectedDisplayPins = new LinkedHashMap<>();
        extraction.outputComponentIds().forEach((signal, oldId) -> {
            String newId = layout.outputComponentIds().get(signal);
            PlacedComponent old = oldById.get(oldId);
            labelsByNewId.put(newId,
                    DisplayComponent.isDisplay(old.typeId()) ? signal : old.label());
            if (DisplayComponent.isDisplay(old.typeId())) {
                String originalPin = DisplayComponent.sinkPins(original).stream()
                        .filter(sink -> sink.componentId().equals(oldId)
                                && sink.portName().equals(signal))
                        .map(DisplayComponent.SinkPin::pinId)
                        .findFirst().orElseThrow();
                projectedDisplayPins.put(newId + ".in0", oldId + "." + originalPin);
            } else {
                newToOldIds.put(newId, oldId);
            }
        });
        extraction.gateComponentIds().forEach((signal, oldId) -> {
            String newId = layout.gateComponentIds().get(signal);
            newToOldIds.put(newId, oldId);
            labelsByNewId.put(newId, oldById.get(oldId).label());
        });
        extraction.constantComponentIds().forEach((signal, oldId) -> {
            String newId = layout.constantComponentIds().get(signal);
            newToOldIds.put(newId, oldId);
            labelsByNewId.put(newId, oldById.get(oldId).label());
        });

        List<PlacedComponent> components = new ArrayList<>();
        for (PlacedComponent component : layout.schematic().components()) {
            components.add(new PlacedComponent(
                    component.id(), component.typeId(), component.x(), component.y(),
                    Facing.EAST, component.attributes(),
                    labelsByNewId.getOrDefault(component.id(), component.label())));
        }

        Schematic replacement = new Schematic(definitions);
        replacement.restoreSnapshot(new SchematicSnapshot(components, layout.schematic().wires()));
        replacement.setUndefinedInputMode(original.undefinedInputMode());
        extraction.inputComponentIds().forEach((signal, oldId) ->
                replacement.setInputValue(
                        layout.inputComponentIds().get(signal), original.inputValue(oldId)));
        extraction.clockComponentIds().forEach((signal, oldId) ->
                replacement.setClockValue(
                        layout.clockComponentIds().get(signal), original.clockValue(oldId)));

        if (projectedDisplayPins.isEmpty()) {
            FeedbackConnectivityVerifier.verify(original, replacement, newToOldIds);
        } else {
            Map<String, String> rebuiltToOriginalPins = new LinkedHashMap<>(projectedDisplayPins);
            for (Connectivity.PinPosition pin : replacement.pinPositions()) {
                String rebuiltKey = pin.componentId() + "." + pin.pinId();
                if (rebuiltToOriginalPins.containsKey(rebuiltKey)) {
                    continue;
                }
                String originalId = newToOldIds.get(pin.componentId());
                if (originalId == null) {
                    throw new IllegalStateException(
                            "Feedback display tidy lost component mapping for " + pin.componentId());
                }
                rebuiltToOriginalPins.put(rebuiltKey, originalId + "." + pin.pinId());
            }
            FeedbackConnectivityVerifier.verifyPinProjection(
                    original, replacement, rebuiltToOriginalPins);
        }
        int primarySourceCount = extraction.inputComponentIds().size()
                + extraction.clockComponentIds().size();
        return new TidyResult(replacement, primarySourceCount, 0, false, true);
    }

    private static Schematic preserveLabelsAndInputValues(
            Schematic original,
            SchematicNetlistExtractor.Extraction extraction,
            SchematicLayout.LayoutResult layout,
            List<GateDef> definitions) {
        Map<String, PlacedComponent> oldById = new HashMap<>();
        for (PlacedComponent component : original.components()) {
            oldById.put(component.id(), component);
        }

        Map<String, String> labelsByNewId = new HashMap<>();
        extraction.inputComponentIds().forEach((name, oldId) -> {
            String newId = layout.inputComponentIds().get(name);
            labelsByNewId.put(newId, oldById.get(oldId).label());
        });
        extraction.outputComponentIds().forEach((name, oldId) -> {
            String newId = layout.outputComponentIds().get(name);
            PlacedComponent old = oldById.get(oldId);
            labelsByNewId.put(newId,
                    DisplayComponent.isDisplay(old.typeId()) ? name : old.label());
        });
        extraction.gateComponentIds().forEach((signal, oldId) -> {
            String newId = layout.gateComponentIds().get(signal);
            if (newId != null) {
                labelsByNewId.put(newId, oldById.get(oldId).label());
            }
        });
        original.components().stream()
                .filter(PlacedComponent::isFixedSource)
                .sorted(Comparator.comparing(PlacedComponent::id))
                .forEach(source -> {
                    String literal = source.fixedSourceValue()
                            == io.github.evilalee.gatelab.model.Value.ONE ? "1" : "0";
                    String newId = layout.constantComponentIds().get(literal);
                    if (newId != null) {
                        labelsByNewId.putIfAbsent(newId, source.label());
                    }
                });

        List<PlacedComponent> components = new ArrayList<>();
        for (PlacedComponent component : layout.schematic().components()) {
            components.add(new PlacedComponent(
                    component.id(), component.typeId(), component.x(), component.y(),
                    Facing.EAST, component.attributes(),
                    labelsByNewId.getOrDefault(component.id(), component.label())));
        }

        Schematic replacement = new Schematic(definitions);
        replacement.restoreSnapshot(new SchematicSnapshot(components, layout.schematic().wires()));
        replacement.setUndefinedInputMode(original.undefinedInputMode());
        extraction.inputComponentIds().forEach((name, oldId) ->
                replacement.setInputValue(
                        layout.inputComponentIds().get(name), original.inputValue(oldId)));
        return replacement;
    }

    private static void verifyEquivalent(
            Schematic original,
            Schematic tidied,
            SchematicNetlistExtractor.Extraction extraction,
            SchematicLayout.LayoutResult layout,
            List<GateDef> definitions) {
        List<String> inputNames = extraction.netlist().inputs();
        Map<String, String> oldOutputIds = extraction.outputComponentIds();
        Map<String, String> newOutputIds = layout.outputComponentIds();

        Schematic before = copy(original, definitions);
        Schematic after = copy(tidied, definitions);
        SchematicCompiler.CompiledCircuit beforeCompiled =
                SchematicCompiler.compileCircuit(before);
        SchematicCompiler.CompiledCircuit afterCompiled =
                SchematicCompiler.compileCircuit(after);
        Simulator beforeSimulator = new Simulator(beforeCompiled.circuit());
        Simulator afterSimulator = new Simulator(afterCompiled.circuit());

        InputPin[] beforeInputs = new InputPin[inputNames.size()];
        InputPin[] afterInputs = new InputPin[inputNames.size()];
        for (int index = 0; index < inputNames.size(); index++) {
            String name = inputNames.get(index);
            beforeInputs[index] = Objects.requireNonNull(
                    beforeCompiled.inputs().get(extraction.inputComponentIds().get(name)),
                    "missing compiled input before tidy: " + name);
            afterInputs[index] = Objects.requireNonNull(
                    afterCompiled.inputs().get(layout.inputComponentIds().get(name)),
                    "missing compiled input after tidy: " + name);
        }

        Map<String, PlacedComponent> beforeById = new HashMap<>();
        for (PlacedComponent component : before.components()) {
            beforeById.put(component.id(), component);
        }
        Map<String, OutputProbe> beforeAllProbes = new HashMap<>(beforeCompiled.outputs());
        for (Component component : beforeCompiled.circuit().components()) {
            if (component instanceof OutputProbe probe) {
                beforeAllProbes.put(probe.id(), probe);
            }
        }
        List<DisplayComponent.SinkPin> beforeDisplaySinks = DisplayComponent.sinkPins(before);

        List<String> outputNames = List.copyOf(oldOutputIds.keySet());
        OutputProbe[] beforeProbes = new OutputProbe[outputNames.size()];
        OutputProbe[] afterProbes = new OutputProbe[outputNames.size()];
        for (int index = 0; index < outputNames.size(); index++) {
            String name = outputNames.get(index);
            String oldComponentId = oldOutputIds.get(name);
            PlacedComponent oldComponent = Objects.requireNonNull(
                    beforeById.get(oldComponentId),
                    "missing component before tidy: " + oldComponentId);
            if (DisplayComponent.isDisplay(oldComponent.typeId())) {
                DisplayComponent.SinkPin sink = beforeDisplaySinks.stream()
                        .filter(candidate -> candidate.componentId().equals(oldComponentId)
                                && candidate.portName().equals(name))
                        .findFirst().orElseThrow();
                String probeId = oldComponentId + "."
                        + sink.pinName().toLowerCase(Locale.ROOT);
                beforeProbes[index] = Objects.requireNonNull(
                        beforeAllProbes.get(probeId),
                        "missing display probe before tidy: " + probeId);
            } else {
                beforeProbes[index] = Objects.requireNonNull(
                        beforeCompiled.outputs().get(oldComponentId),
                        "missing output probe before tidy: " + oldComponentId);
            }
            String newComponentId = newOutputIds.get(name);
            afterProbes[index] = Objects.requireNonNull(
                    afterCompiled.outputs().get(newComponentId),
                    "missing output probe after tidy: " + newComponentId);
        }

        int rowCount = 1 << inputNames.size();
        for (int row = 0; row < rowCount; row++) {
            for (int index = 0; index < inputNames.size(); index++) {
                int shift = inputNames.size() - 1 - index;
                Value bit = ((row >>> shift) & 1) != 0 ? Value.ONE : Value.ZERO;
                beforeSimulator.setInputValue(beforeInputs[index], bit);
                afterSimulator.setInputValue(afterInputs[index], bit);
            }

            beforeSimulator.settle();
            afterSimulator.settle();
            if (beforeSimulator.isOscillating() || afterSimulator.isOscillating()) {
                throw new IllegalStateException(
                        "Tidy circuit equivalence check oscillated on input row " + row + ".");
            }
            for (int index = 0; index < outputNames.size(); index++) {
                Value oldValue = beforeSimulator.getProbeValue(beforeProbes[index]);
                Value newValue = afterSimulator.getProbeValue(afterProbes[index]);
                if (oldValue != newValue) {
                    throw new IllegalStateException(
                            "Tidy circuit equivalence check failed on row " + row
                                    + " for output " + outputNames.get(index)
                                    + ": before=" + oldValue + ", after=" + newValue + ".");
                }
            }
        }
    }

    private static Schematic copy(Schematic source, List<GateDef> definitions) {
        Schematic copy = new Schematic(definitions);
        copy.restoreSnapshot(SchematicSnapshot.capture(source));
        copy.setUndefinedInputMode(source.undefinedInputMode());
        for (PlacedComponent component : source.components()) {
            if (component.typeId().equals("input")) {
                copy.setInputValue(component.id(), source.inputValue(component.id()));
            }
        }
        return copy;
    }

}
