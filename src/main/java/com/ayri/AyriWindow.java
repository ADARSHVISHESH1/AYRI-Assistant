package com.ayri;

import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;

public class AyriWindow extends JFrame {

    private final OrbPanel panel;

    public AyriWindow() {
        setTitle("AYRI");
        setSize(680, 460);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLocationRelativeTo(null);
        setResizable(false);
        getContentPane().setBackground(Color.BLACK);

        panel = new OrbPanel();
        add(panel);

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                System.exit(0);
            }
        });
    }

    public void setSpeaking(boolean speaking) {
        panel.setSpeaking(speaking);
    }

    public void setAudioLevel(float level) {
        panel.setAudioLevel(level);
    }

    public static AyriWindow launch() {
        final AyriWindow[] holder = new AyriWindow[1];
        try {
            SwingUtilities.invokeAndWait(() -> {
                AyriWindow win = new AyriWindow();
                win.setVisible(true);
                holder[0] = win;
            });
        } catch (Exception e) {
            e.printStackTrace();
        }
        return holder[0];
    }

    private static class OrbPanel extends JPanel {

        private double phase = 0.0;
        private volatile boolean speaking = false;
        private volatile float audioLevel = 0.0f;
        private float smoothLevel = 0.0f;

        private static final Color CYAN = new Color(0, 230, 255);
        private static final Color MAGENTA = new Color(255, 80, 210);
        private static final Color TEAL = new Color(60, 255, 190);

        public OrbPanel() {
            setBackground(Color.BLACK);
            Timer timer = new Timer(16, e -> {
                float target = speaking ? Math.max(0.25f, audioLevel) : 0.0f;
                smoothLevel += (target - smoothLevel) * 0.22f;
                phase += speaking ? (0.09 + smoothLevel * 0.08) : 0.025;
                if (!speaking) {
                    audioLevel *= 0.85f;
                }
                repaint();
            });
            timer.start();
        }

        public void setSpeaking(boolean speaking) {
            this.speaking = speaking;
        }

        public void setAudioLevel(float level) {
            this.audioLevel = Math.min(1.0f, Math.max(0.0f, level));
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g;
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            int w = getWidth();
            int h = getHeight();
            double cx = w / 2.0;
            double cy = (h - 24) / 2.0;

            double baseRadius = 86.0 + smoothLevel * 18.0 + Math.sin(phase * 1.5) * 3.0;

            drawSideWave(g2, w, cy, CYAN, 0.0, 1.0, 0.55f);
            drawSideWave(g2, w, cy, MAGENTA, 1.9, -1.2, 0.45f);

            float glowRadius = (float) (baseRadius * 1.55);
            RadialGradientPaint glow = new RadialGradientPaint(
                    new Point2D.Double(cx, cy),
                    glowRadius,
                    new float[]{0.0f, 0.45f, 0.72f, 1.0f},
                    new Color[]{
                            new Color(245, 252, 255, 255),
                            new Color(185, 220, 255, 220),
                            new Color(80, 150, 255, 70),
                            new Color(0, 0, 0, 0)
                    }
            );
            g2.setPaint(glow);
            g2.fillOval(
                    (int) (cx - glowRadius),
                    (int) (cy - glowRadius),
                    (int) (glowRadius * 2),
                    (int) (glowRadius * 2)
            );

            drawWavyRing(g2, cx, cy, baseRadius, 5, 1.0, 0.0, CYAN);
            drawWavyRing(g2, cx, cy, baseRadius * 1.02, 6, -1.15, 2.1, MAGENTA);
            drawWavyRing(g2, cx, cy, baseRadius * 0.98, 4, 0.85, 4.2, TEAL);

            g2.setFont(new Font(Font.MONOSPACED, Font.BOLD, 13));
            g2.setColor(speaking ? CYAN : new Color(130, 175, 225));
            String status = speaking ? "AYRI - SPEAKING" : "AYRI - LISTENING";
            int textWidth = g2.getFontMetrics().stringWidth(status);
            g2.drawString(status, (w - textWidth) / 2, h - 22);
        }

        private void drawWavyRing(Graphics2D g2, double cx, double cy, double radius,
                                  int lobes, double speed, double offset, Color color) {
            Path2D path = new Path2D.Double();
            int steps = 180;
            double amp = 4.5 + smoothLevel * 14.0;

            for (int i = 0; i <= steps; i++) {
                double theta = (2.0 * Math.PI * i) / steps;
                double wave = Math.sin(theta * lobes + phase * speed * 2.2 + offset) * amp
                        + Math.cos(theta * (lobes - 2) - phase * speed + offset) * (amp * 0.45);
                double r = radius + wave;
                double x = cx + Math.cos(theta) * r;
                double y = cy + Math.sin(theta) * r;

                if (i == 0) {
                    path.moveTo(x, y);
                } else {
                    path.lineTo(x, y);
                }
            }
            path.closePath();

            g2.setColor(new Color(color.getRed(), color.getGreen(), color.getBlue(), 60));
            g2.setStroke(new BasicStroke(7.0f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.draw(path);

            g2.setColor(new Color(color.getRed(), color.getGreen(), color.getBlue(), 230));
            g2.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.draw(path);
        }

        private void drawSideWave(Graphics2D g2, int width, double cy, Color color,
                                  double offset, double speed, float alphaScale) {
            Path2D path = new Path2D.Double();
            double amp = 6.0 + smoothLevel * 28.0;
            int step = 4;

            for (int x = 0; x <= width; x += step) {
                double norm = (x - width / 2.0) / (width / 2.0);
                double envelope = Math.max(0.0, 1.0 - norm * norm * 0.85);
                double y = cy + Math.sin(x * 0.028 + phase * speed * 2.0 + offset) * amp * envelope
                        + Math.sin(x * 0.065 - phase * speed * 1.4) * (amp * 0.35) * envelope;

                if (x == 0) {
                    path.moveTo(x, y);
                } else {
                    path.lineTo(x, y);
                }
            }

            int alpha = (int) (alphaScale * (speaking ? 220 : 120));
            g2.setColor(new Color(color.getRed(), color.getGreen(), color.getBlue(), alpha));
            g2.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.draw(path);
        }
    }
}