package io.github.evilalee.gatelab.synth;

import io.github.evilalee.gatelab.model.Connectivity;
import io.github.evilalee.gatelab.model.DisplayComponent;
import io.github.evilalee.gatelab.model.PlacedComponent;
import io.github.evilalee.gatelab.model.Schematic;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/** Converts the current geometric schematic into a validated combinational netlist. */
public final class SchematicNetlistExtractor {
    private record PinKey(String componentId, String pinId) {
    }

    private record OutputSink(PlacedComponent component, String pinId, String signalName) {
    }

    public record Extraction(
            Netlist netlist,
            Map<String, String> inputComponentIds,
            Map<String, String> outputComponentIds,
            Map<String, String> gateComponentIds) {
        public Extraction {
            Objects.requireNonNull(netlist, "netlist");
            inputComponentIds = orderedCopy(inputComponentIds);
            outputComponentIds = orderedCopy(outputComponentIds);
            gateComponentIds = orderedCopy(gateComponentIds);
        }

        public Extraction(
                Netlist netlist,
                Map<String, String> inputComponentIds,
                Map<String, String> outputComponentIds) {
            this(netlist, inputComponentIds, outputComponentIds, Map.of());
        }

        private static Map<String, String> orderedCopy(Map<String, String> source) {
            return java.util.Collections.unmodifiableMap(
                    new LinkedHashMap<>(Objects.requireNonNull(source, "source")));
        }
    }

    private SchematicNetlistExtractor() {
    }

    /**
     * Extracts inputs and outputs in their current visual order. Every gate input
     * and output probe must have exactly one driver; gate outputs may be unused.
     */
    public static Extraction extract(Schematic schematic) {
        Objects.requireNonNull(schematic, "schematic");
        if (!schematic.componentInstances().isEmpty()) {
            throw new IllegalArgumentException(
                    "Expression analysis does not support component instances.");
        }
        List<PlacedComponent> components = schematic.components();
        Map<String, PlacedComponent> byId = new LinkedHashMap<>();
        List<PlacedComponent> inputs = new ArrayList<>();
        List<PlacedComponent> constants = new ArrayList<>();
        List<PlacedComponent> outputs = new ArrayList<>();
        List<PlacedComponent> displays = new ArrayList<>();
        List<PlacedComponent> gates = new ArrayList<>();

        for (PlacedComponent component : components) {
            byId.put(component.id(), component);
            switch (component.typeId()) {
                case "input" -> inputs.add(component);
                case "constant", "vcc", "gnd" -> constants.add(component);
                case "output" -> outputs.add(component);
                case "seg7", "hexdigit" -> displays.add(component);
                default -> {
                    GateOperator operator;
                    try {
                        operator = GateOperator.valueOf(
                                component.typeId().toUpperCase(java.util.Locale.ROOT));
                    } catch (IllegalArgumentException exception) {
                        throw new IllegalArgumentException(
                                "Unsupported component: " + component.typeId());
                    }
                    int actualInputs = schematic.definitionFor(component).inputs().size();
                    if (!operator.acceptsInputCount(actualInputs)) {
                        throw new IllegalArgumentException(
                                "Unsupported input count for " + component.typeId()
                                        + ": expected " + operator.minimumInputCount()
                                        + ".." + operator.maximumInputCount()
                                        + ", found " + actualInputs);
                    }
                    gates.add(component);
                }
            }
        }

        Comparator<PlacedComponent> visualOrder = Comparator
                .comparingInt(PlacedComponent::y)
                .thenComparingInt(PlacedComponent::x)
                .thenComparing(PlacedComponent::id);
        inputs.sort(visualOrder);
        outputs.sort(visualOrder);
        displays.sort(visualOrder);
        gates.sort(visualOrder);

        Map<String, String> inputNames = assignNames(inputs, "In", true);
        Map<String, String> outputNames = assignNames(outputs, "Out", false);
        Map<String, String> inputIds = new LinkedHashMap<>();
        Map<String, String> outputIds = new LinkedHashMap<>();
        for (PlacedComponent input : inputs) {
            inputIds.put(inputNames.get(input.id()), input.id());
        }
        List<OutputSink> outputSinks = new ArrayList<>();
        Set<String> usedOutputNames = new HashSet<>(outputNames.values());
        for (PlacedComponent output : outputs) {
            String name = outputNames.get(output.id());
            outputIds.put(name, output.id());
            outputSinks.add(new OutputSink(output, "in0", name));
        }
        for (DisplayComponent.SinkPin sink : DisplayComponent.sinkPins(schematic)) {
            String name = sink.portName();
            if (!name.matches("[A-Za-z][A-Za-z0-9_]*")) {
                throw new IllegalArgumentException(
                        "Display output name '" + name + "' must be a valid signal name.");
            }
            if (!usedOutputNames.add(name)) {
                throw new IllegalArgumentException("Duplicate component output name: " + name);
            }
            PlacedComponent display = byId.get(sink.componentId());
            outputSinks.add(new OutputSink(display, sink.pinId(), name));
            outputIds.put(name, sink.componentId());
        }
        outputSinks.sort(Comparator
                .comparingInt((OutputSink sink) -> sink.component().y())
                .thenComparingInt(sink -> sink.component().x())
                .thenComparing(sink -> sink.component().id())
                .thenComparing(OutputSink::pinId));
        if (outputSinks.isEmpty()) {
            throw new IllegalArgumentException(
                    "Tidy circuit requires at least one Output component or display.");
        }

        Map<String, String> constantSignals = new LinkedHashMap<>();
        for (PlacedComponent constant : constants) {
            String value = constant.fixedSourceValue() == io.github.evilalee.gatelab.model.Value.ONE
                    ? "1" : "0";
            constantSignals.put(constant.id(), value);
        }

        Map<String, String> gateSignals = new LinkedHashMap<>();
        Set<String> reservedSignals = new HashSet<>(inputNames.values());
        int nextGate = 1;
        for (PlacedComponent gate : gates) {
            String signal;
            do {
                signal = "g" + nextGate++;
            } while (!reservedSignals.add(signal));
            gateSignals.put(gate.id(), signal);
        }

        Connectivity.Result topology = Connectivity.analyze(
                schematic.pinPositions(), schematic.wires());
        Map<PinKey, Connectivity.Net> netByPin = new HashMap<>();
        Map<Connectivity.Net, List<Connectivity.PinPosition>> driversByNet =
                new LinkedHashMap<>();
        for (Connectivity.Net net : topology.nets()) {
            List<Connectivity.PinPosition> drivers = new ArrayList<>();
            for (Connectivity.PinPosition pin : net.pins()) {
                PlacedComponent component = byId.get(pin.componentId());
                if (component == null) {
                    throw new IllegalStateException(
                            "Connectivity references an unknown component: " + pin.componentId());
                }
                netByPin.put(new PinKey(pin.componentId(), pin.pinId()), net);
                if (pin.pinId().equals("out") && !component.typeId().equals("output")) {
                    drivers.add(pin);
                }
            }
            if (drivers.size() > 1) {
                throw new IllegalArgumentException(
                        "Net has more than one driver: "
                                + drivers.stream().map(pin -> pin.componentId() + "."
                                        + pin.pinId()).toList());
            }
            driversByNet.put(net, drivers);
        }

        Map<Connectivity.Net, String> signalByNet = new HashMap<>();
        for (Map.Entry<Connectivity.Net, List<Connectivity.PinPosition>> entry
                : driversByNet.entrySet()) {
            if (entry.getValue().isEmpty()) {
                continue;
            }
            Connectivity.PinPosition driver = entry.getValue().getFirst();
            PlacedComponent component = byId.get(driver.componentId());
            String signal = switch (component.typeId()) {
                case "input" -> inputNames.get(component.id());
                case "constant", "vcc", "gnd" -> constantSignals.get(component.id());
                default -> gateSignals.get(component.id());
            };
            if (signal == null) {
                throw new IllegalStateException(
                        "Could not assign a signal to driver " + component.id());
            }
            signalByNet.put(entry.getKey(), signal);
        }

        List<Netlist.Gate> netlistGates = new ArrayList<>();
        Map<String, String> gateIds = new LinkedHashMap<>();
        for (PlacedComponent gate : gates) {
            GateOperator operator = GateOperator.valueOf(
                    gate.typeId().toUpperCase(java.util.Locale.ROOT));
            List<String> sources = new ArrayList<>();
            for (int index = 0; index < schematic.definitionFor(gate).inputs().size(); index++) {
                sources.add(requireDrivenSignal(
                        netByPin.get(new PinKey(gate.id(), "in" + index)),
                        signalByNet,
                        gate.typeId() + " " + gate.id() + " input " + index));
            }
            String signal = gateSignals.get(gate.id());
            netlistGates.add(new Netlist.Gate(signal, operator, sources));
            gateIds.put(signal, gate.id());
        }

        List<Netlist.Output> netlistOutputs = new ArrayList<>();
        for (OutputSink sink : outputSinks) {
            String source = requireDrivenSignal(
                    netByPin.get(new PinKey(sink.component().id(), sink.pinId())),
                    signalByNet,
                    "Display/Output " + sink.component().id() + "." + sink.pinId());
            netlistOutputs.add(new Netlist.Output(sink.signalName(), source));
        }

        Netlist netlist = new Netlist(
                inputs.stream().map(input -> inputNames.get(input.id())).toList(),
                netlistOutputs,
                netlistGates);
        return new Extraction(netlist, inputIds, outputIds, gateIds);
    }

    private static String requireDrivenSignal(
            Connectivity.Net net,
            Map<Connectivity.Net, String> signalByNet,
            String pinDescription) {
        if (net == null || net.pins().isEmpty()) {
            throw new IllegalArgumentException(pinDescription + " is not connected.");
        }
        if (net.segments().isEmpty() && net.pins().size() == 1) {
            throw new IllegalArgumentException(pinDescription + " is bare (unconnected).");
        }
        String signal = signalByNet.get(net);
        if (signal == null) {
            throw new IllegalArgumentException(
                    pinDescription + " is connected to a net with no driver.");
        }
        return signal;
    }

    private static Map<String, String> assignNames(
            List<PlacedComponent> components,
            String generatedPrefix,
            boolean allowLiteralConstantLabels) {
        Map<String, String> names = new LinkedHashMap<>();
        Set<String> used = new HashSet<>();
        for (PlacedComponent component : components) {
            if (component.label().isBlank()) {
                continue;
            }
            String label = component.label().trim();
            // Expression layouts use ordinary input switches labeled 0 and 1 as constant sources.
            if (allowLiteralConstantLabels && (label.equals("0") || label.equals("1"))) {
                continue;
            }
            if (!label.matches("[A-Za-z][A-Za-z0-9_]*")) {
                throw new IllegalArgumentException(
                        "Label '" + component.label()
                                + "' must be a valid signal name (letters, digits and underscores).");
            }
            if (!used.add(label)) {
                throw new IllegalArgumentException("Duplicate component label: " + label);
            }
            names.put(component.id(), label);
        }
        int generated = 1;
        for (PlacedComponent component : components) {
            if (names.containsKey(component.id())) {
                continue;
            }
            String name;
            do {
                name = generatedPrefix + generated++;
            } while (!used.add(name));
            names.put(component.id(), name);
        }
        return names;
    }
}
