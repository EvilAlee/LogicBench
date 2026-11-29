package io.github.evilalee.gatelab.ui;

import io.github.evilalee.gatelab.model.Value;
import io.github.evilalee.gatelab.sim.SignalRecorder;
import org.junit.jupiter.api.Test;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WaveformPanelTest {
    @Test
    void sampleCellsAdvanceLeftToRightAndNewestCellEndsAtRightEdge() {
        int traceRight = 200;

        assertEquals(164, WaveformPanel.sampleX(0, 3, traceRight));
        assertEquals(176, WaveformPanel.sampleX(1, 3, traceRight));
        assertEquals(188, WaveformPanel.sampleX(2, 3, traceRight));
        assertEquals(traceRight,
                WaveformPanel.sampleX(2, 3, traceRight) + WaveformPanel.SAMPLE_WIDTH);
    }

    @Test
    void oneSampleOccupiesTheCellImmediatelyBeforeTheRightEdge() {
        assertEquals(88, WaveformPanel.sampleX(0, 1, 100));
    }

    @Test
    void sampleCoordinateRejectsEmptyHistoryAndOutOfRangeIndexes() {
        assertThrows(IllegalArgumentException.class,
                () -> WaveformPanel.sampleX(0, 0, 100));
        assertThrows(IllegalArgumentException.class,
                () -> WaveformPanel.sampleX(-1, 2, 100));
        assertThrows(IllegalArgumentException.class,
                () -> WaveformPanel.sampleX(2, 2, 100));
    }

    @Test
    void signalLabelsArePinnedInScrollPaneRowHeaderAndSynchronizedWithWaveformRows() {
        SignalRecorder recorder = new SignalRecorder();
        for (int index = 0; index < 80; index++) {
            recorder.record(Map.of(
                    "CLK", index % 2 == 0 ? Value.ONE : Value.ZERO,
                    "D0", Value.ONE,
                    "D1", Value.ZERO,
                    "DOUT", Value.ZERO));
        }

        WaveformPanel panel = new WaveformPanel(recorder);
        panel.setBounds(0, 0, 320, 140);
        panel.doLayout();
        panel.scrollPane().setBounds(0, 0, 320, 140);
        panel.scrollPane().doLayout();
        panel.refresh();
        panel.scrollToLatestSampleNow();
        panel.scrollPane().doLayout();

        assertNotNull(panel.scrollPane().getRowHeader(),
                "scroll pane must install a fixed rowHeader viewport for signal names");
        assertSame(panel.rowHeaderComponent(), panel.scrollPane().getRowHeader().getView());
        assertEquals(4 * WaveformPanel.ROW_HEIGHT,
                panel.rowHeaderComponent().getPreferredSize().height);
        assertEquals(panel.scrollPane().getViewport().getView().getPreferredSize().height,
                panel.rowHeaderComponent().getPreferredSize().height);
        assertTrue(panel.scrollPane().getViewport().getViewPosition().x > 0,
                "trace viewport must scroll horizontally to follow the latest sample");
        assertEquals(0, panel.scrollPane().getRowHeader().getViewPosition().x,
                "row header signal labels must remain horizontally pinned at x=0");

        BufferedImage headerImg = new BufferedImage(120, 80, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2 = headerImg.createGraphics();
        try {
            panel.rowHeaderComponent().setSize(120, 80);
            assertDoesNotThrow(() -> panel.rowHeaderComponent().paint(g2));
        } finally {
            g2.dispose();
        }
    }
}
