import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.*;
import java.util.*;
import java.util.List;
import java.util.prefs.Preferences;

class CosmicSerpent extends JFrame {

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new CosmicSerpent());
    }

    public CosmicSerpent() {
        setTitle("COSMIC SERPENT");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setResizable(false);
        GamePanel panel = new GamePanel();
        add(panel);
        pack();
        setLocationRelativeTo(null);
        setVisible(true);
        panel.requestFocusInWindow();
    }
}

class GamePanel extends JPanel implements ActionListener {

    // Grid settings
    static final int GRID = 20;
    static final int COLS = 25;
    static final int ROWS = 25;
    static final int W = COLS * GRID;
    static final int H = ROWS * GRID;

    // Colors
    static final Color BG = new Color(6, 6, 24);
    static final Color CYAN = new Color(0, 255, 247);
    static final Color PURPLE = new Color(191, 0, 255);
    static final Color PINK = new Color(255, 0, 144);
    static final Color GOLD = new Color(255, 215, 0);
    static final Color DARK = new Color(2, 2, 15);

    // Game state
    enum State { START, PLAYING, PAUSED, GAMEOVER }
    State state = State.START;

    LinkedList<Point> snake = new LinkedList<>();
    Point dir = new Point(1, 0);
    Point nextDir = new Point(1, 0);
    Point food = new Point(0, 0);
    int score = 0, level = 1, best = 0;

    // Animation
    javax.swing.Timer gameTimer;
    javax.swing.Timer animTimer;
    double foodPulse = 0;
    List<Star> stars = new ArrayList<>();
    List<Particle> particles = new ArrayList<>();
    List<TrailPoint> trail = new ArrayList<>();
    double titleHue = 0;
    boolean newRecord = false;

    // Preferences
    Preferences prefs = Preferences.userNodeForPackage(GamePanel.class);

    // Font
    Font orbitron, orbitronBig, orbitronSmall, exoFont;

    static class Star {
        double x, y, size, alpha, twinkle;
        Star(double x, double y, double size, double alpha, double twinkle) {
            this.x = x; this.y = y; this.size = size; this.alpha = alpha; this.twinkle = twinkle;
        }
    }

    static class Particle {
        double x, y, vx, vy, life, size;
        Color color;
        Particle(double x, double y, double vx, double vy, double size, Color color) {
            this.x = x; this.y = y; this.vx = vx; this.vy = vy;
            this.size = size; this.life = 1.0; this.color = color;
        }
    }

    static class TrailPoint {
        int x, y;
        double alpha;
        TrailPoint(int x, int y) { this.x = x; this.y = y; this.alpha = 1.0; }
    }

    public GamePanel() {
        setPreferredSize(new Dimension(W, H + 80));
        setBackground(DARK);
        setFocusable(true);

        best = prefs.getInt("cosmicBest", 0);

        // Load/create fonts
        try {
            orbitron = new Font("Orbitron", Font.BOLD, 28);
            orbitronBig = new Font("Orbitron", Font.BOLD, 42);
            orbitronSmall = new Font("Orbitron", Font.PLAIN, 13);
            exoFont = new Font("Exo 2", Font.PLAIN, 14);
        } catch (Exception e) {
            orbitron = new Font("Courier New", Font.BOLD, 28);
            orbitronBig = new Font("Courier New", Font.BOLD, 42);
            orbitronSmall = new Font("Courier New", Font.PLAIN, 13);
            exoFont = new Font("Courier New", Font.PLAIN, 14);
        }

        initStars();

        // Animation timer - 60fps
        animTimer = new javax.swing.Timer(16, e -> {
            foodPulse += 0.1;
            titleHue = (titleHue + 0.5) % 360;
            animateStars();
            updateParticles();
            repaint();
        });
        animTimer.start();

        // Keyboard
        addKeyListener(new KeyAdapter() {
            public void keyPressed(KeyEvent e) {
                int k = e.getKeyCode();
                switch (k) {
                    case KeyEvent.VK_UP: case KeyEvent.VK_W:
                        if (dir.y != 1) nextDir = new Point(0, -1); break;
                    case KeyEvent.VK_DOWN: case KeyEvent.VK_S:
                        if (dir.y != -1) nextDir = new Point(0, 1); break;
                    case KeyEvent.VK_LEFT: case KeyEvent.VK_A:
                        if (dir.x != 1) nextDir = new Point(-1, 0); break;
                    case KeyEvent.VK_RIGHT: case KeyEvent.VK_D:
                        if (dir.x != -1) nextDir = new Point(1, 0); break;
                    case KeyEvent.VK_P:
                        if (state == State.PLAYING) { state = State.PAUSED; gameTimer.stop(); }
                        else if (state == State.PAUSED) { state = State.PLAYING; gameTimer.start(); }
                        break;
                    case KeyEvent.VK_ESCAPE:
                        if (state == State.PLAYING || state == State.PAUSED) endGame();
                        break;
                    case KeyEvent.VK_ENTER: case KeyEvent.VK_SPACE:
                        if (state == State.START || state == State.GAMEOVER) startGame();
                        else if (state == State.PAUSED) { state = State.PLAYING; gameTimer.start(); }
                        break;
                }
            }
        });

        // Mouse click for start/retry buttons
        addMouseListener(new MouseAdapter() {
            public void mouseClicked(MouseEvent e) {
                if (state == State.START || state == State.GAMEOVER) {
                    // Check if click is on button area
                    Rectangle btn = getButtonRect();
                    if (btn.contains(e.getPoint())) startGame();
                }
            }
        });
    }

    Rectangle getButtonRect() {
        int bw = 180, bh = 40;
        int bx = W / 2 - bw / 2;
        int by;
        // drawButton draws at cy = 50 + H/2 + offset, button top = cy - bh/2
        if (state == State.START)    by = 50 + H / 2 + 30 - bh / 2;
        else                          by = 50 + H / 2 + 55 - bh / 2;
        return new Rectangle(bx, by, bw, bh);
    }

    void initStars() {
        stars.clear();
        Random rnd = new Random();
        for (int i = 0; i < 80; i++) {
            stars.add(new Star(
                    rnd.nextDouble() * COLS,
                    rnd.nextDouble() * ROWS,
                    rnd.nextDouble() * 1.2 + 0.3,
                    rnd.nextDouble() * 0.6 + 0.1,
                    rnd.nextDouble() * Math.PI * 2
            ));
        }
    }

    void animateStars() {
        for (Star s : stars) s.twinkle += 0.03;
    }

    void updateParticles() {
        Iterator<Particle> it = particles.iterator();
        while (it.hasNext()) {
            Particle p = it.next();
            p.x += p.vx; p.y += p.vy;
            p.vx *= 0.92; p.vy *= 0.92;
            p.life -= 0.04;
            if (p.life <= 0) it.remove();
        }
    }

    void spawnParticles(double x, double y) {
        Color[] cols = {PINK, CYAN, PURPLE, GOLD};
        Random rnd = new Random();
        for (int i = 0; i < 14; i++) {
            double angle = (Math.PI * 2 / 14) * i + rnd.nextDouble() * 0.5;
            double speed = rnd.nextDouble() * 3 + 1;
            particles.add(new Particle(x, y,
                    Math.cos(angle) * speed,
                    Math.sin(angle) * speed,
                    rnd.nextDouble() * 3 + 1,
                    cols[rnd.nextInt(cols.length)]));
        }
    }

    void startGame() {
        snake.clear();
        // addFirst: last added = head. Head at x=14, body extends left
        snake.addFirst(new Point(12, 12)); // tail
        snake.addFirst(new Point(13, 12)); // body
        snake.addFirst(new Point(14, 12)); // head
        dir = new Point(1, 0);
        nextDir = new Point(1, 0);
        score = 0; level = 1;
        particles.clear(); trail.clear();
        food = randomFood();
        state = State.PLAYING;
        newRecord = false;
        initStars();

        if (gameTimer != null) gameTimer.stop();
        gameTimer = new javax.swing.Timer(getSpeed(), this);
        gameTimer.start();
    }

    Point randomFood() {
        Random rnd = new Random();
        Point p;
        do {
            p = new Point(rnd.nextInt(COLS), rnd.nextInt(ROWS));
        } while (snake.contains(p));
        return p;
    }

    int getSpeed() {
        return Math.max(60, 140 - (level - 1) * 15);
    }

    String getLevelName() {
        String[] names = {"DEEP SPACE","ASTEROID BELT","NEBULA ZONE","PULSAR FIELD","BLACK HOLE RIM","GALACTIC CORE"};
        return "SECTOR " + level + " — " + names[Math.min(level - 1, names.length - 1)];
    }

    @Override
    public void actionPerformed(ActionEvent e) {
        if (state != State.PLAYING) return;

        dir = new Point(nextDir.x, nextDir.y);
        Point head = new Point(snake.getFirst().x + dir.x, snake.getFirst().y + dir.y);

        // Wall collision
        if (head.x < 0 || head.x >= COLS || head.y < 0 || head.y >= ROWS) {
            endGame(); return;
        }
        // Self collision
        if (snake.contains(head)) {
            endGame(); return;
        }

        snake.addFirst(head);
        trail.add(0, new TrailPoint(head.x, head.y));
        while (trail.size() > 8) trail.remove(trail.size() - 1);

        if (head.equals(food)) {
            score += level * 10;
            spawnParticles(food.x * GRID + GRID / 2.0, food.y * GRID + GRID / 2.0);
            food = randomFood();

            int newLevel = score / 100 + 1;
            if (newLevel != level) {
                level = newLevel;
                gameTimer.setDelay(getSpeed());
            }
        } else {
            snake.removeLast();
        }
    }

    void endGame() {
        state = State.GAMEOVER;
        if (gameTimer != null) gameTimer.stop();

        newRecord = score > best;
        if (newRecord) {
            best = score;
            prefs.putInt("cosmicBest", best);
        }
    }

    // ─── PAINTING ──────────────────────────────────────────────────────────────

    @Override
    protected void paintComponent(Graphics g0) {
        super.paintComponent(g0);
        Graphics2D g = (Graphics2D) g0;
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        // Background
        g.setColor(BG);
        g.fillRect(0, 0, W, H + 80);

        drawHUD(g);
        drawStars(g);
        drawGrid(g);
        drawTrail(g);
        drawSnake(g);
        drawFood(g);
        drawParticles(g);

        if (state == State.PAUSED)    drawPaused(g);
        if (state == State.START)     drawStartScreen(g);
        if (state == State.GAMEOVER)  drawGameOver(g);

        drawFooter(g);
    }

    void drawHUD(Graphics2D g) {
        // Top bar background
        g.setColor(new Color(2, 2, 20, 200));
        g.fillRect(0, 0, W, 50);
        g.setColor(new Color(0, 255, 247, 30));
        g.drawLine(0, 50, W, 50);

        // Score
        drawStatBlock(g, "SCORE", String.valueOf(score), W / 2 - 120, 8);
        drawStatBlock(g, "LEVEL", String.valueOf(level), W / 2, 8);
        drawStatBlock(g, "BEST", String.valueOf(Math.max(score, best)), W / 2 + 120, 8);
    }

    void drawStatBlock(Graphics2D g, String label, String value, int cx, int y) {
        g.setFont(new Font("Courier New", Font.PLAIN, 10));
        g.setColor(new Color(0, 255, 247, 100));
        FontMetrics fmL = g.getFontMetrics();
        g.drawString(label, cx - fmL.stringWidth(label) / 2, y + 12);

        g.setFont(new Font("Courier New", Font.BOLD, 22));
        g.setColor(CYAN);
        FontMetrics fmV = g.getFontMetrics();
        // Glow effect
        g.setColor(new Color(0, 255, 247, 40));
        for (int i = 3; i > 0; i--) {
            g.drawString(value, cx - fmV.stringWidth(value) / 2 - i/2, y + 38 + i/2);
            g.drawString(value, cx - fmV.stringWidth(value) / 2 + i/2, y + 38 - i/2);
        }
        g.setColor(CYAN);
        g.drawString(value, cx - fmV.stringWidth(value) / 2, y + 38);
    }

    // Helper: clamp int to [0,255]
    static int clamp(int v) { return Math.max(0, Math.min(255, v)); }
    static int clamp(double v) { return clamp((int) v); }

    void drawStars(Graphics2D g) {
        for (Star s : stars) {
            double alpha = s.alpha * (0.4 + 0.6 * Math.sin(s.twinkle));
            g.setColor(new Color(200, 220, 255, clamp(alpha * 255)));
            double r = s.size;
            g.fill(new Ellipse2D.Double(s.x * GRID - r, s.y * GRID + 50 - r, r * 2, r * 2));
        }
    }

    void drawGrid(Graphics2D g) {
        g.setColor(new Color(0, 100, 150, 15));
        g.setStroke(new BasicStroke(0.5f));
        for (int x = 0; x <= COLS; x++) {
            g.drawLine(x * GRID, 50, x * GRID, 50 + H);
        }
        for (int y = 0; y <= ROWS; y++) {
            g.drawLine(0, 50 + y * GRID, W, 50 + y * GRID);
        }
        g.setStroke(new BasicStroke(1));
    }

    void drawTrail(Graphics2D g) {
        for (int i = 0; i < trail.size(); i++) {
            TrailPoint t = trail.get(i);
            double alpha = (1.0 - (double) i / trail.size()) * 0.18;
            g.setColor(new Color(0, 100, 255, clamp(alpha * 255)));
            g.fillRoundRect(t.x * GRID + 2, 50 + t.y * GRID + 2, GRID - 4, GRID - 4, 4, 4);
        }
    }

    void drawSnake(Graphics2D g) {
        List<Point> segs = new ArrayList<>(snake);
        int n = segs.size();
        for (int i = n - 1; i >= 0; i--) {
            Point seg = segs.get(i);
            boolean isHead = (i == 0);
            double t = (double) i / n;

            if (isHead) {
                // Head glow
                float[] dist = {0f, 1f};
                Color[] cs = {new Color(0, 255, 247, 60), new Color(0, 0, 0, 0)};
                RadialGradientPaint grd = new RadialGradientPaint(
                        new Point2D.Float(seg.x * GRID + GRID / 2f, 50 + seg.y * GRID + GRID / 2f),
                        GRID, dist, cs);
                g.setPaint(grd);
                g.fillOval(seg.x * GRID - GRID/2, 50 + seg.y * GRID - GRID/2, GRID * 2, GRID * 2);

                // Head fill with glow
                g.setPaint(null);
                g.setColor(new Color(0, 255, 247, 80));
                for (int gi = 4; gi > 0; gi--) {
                    g.fillRoundRect(seg.x * GRID - gi, 50 + seg.y * GRID - gi,
                            GRID + gi * 2, GRID + gi * 2, 6, 6);
                }
                g.setColor(CYAN);
                g.fillRoundRect(seg.x * GRID + 1, 50 + seg.y * GRID + 1, GRID - 2, GRID - 2, 5, 5);

                // Eyes
                g.setColor(DARK);
                int[] eyes = getEyes();
                g.fillOval(seg.x * GRID + eyes[0] - 2, 50 + seg.y * GRID + eyes[1] - 2, 4, 4);
                g.fillOval(seg.x * GRID + eyes[2] - 2, 50 + seg.y * GRID + eyes[3] - 2, 4, 4);

            } else {
                int r2 = (int)(0 + t * 100);
                int g2 = (int)(255 - t * 200);
                int b2 = Math.max(0, Math.min(255, (int)(247 + t * 8)));
                g.setColor(new Color(r2, g2, b2));
                int pad = (int)(2 + t * 2);
                g.fillRoundRect(seg.x * GRID + pad, 50 + seg.y * GRID + pad,
                        GRID - pad * 2, GRID - pad * 2, 4, 4);
            }
        }
    }

    int[] getEyes() {
        if (dir.x == 1)  return new int[]{14, 6, 14, 14};
        if (dir.x == -1) return new int[]{6, 6, 6, 14};
        if (dir.y == -1) return new int[]{6, 6, 14, 6};
        return new int[]{6, 14, 14, 14};
    }

    void drawFood(Graphics2D g) {
        double pulse = 0.5 + 0.5 * Math.sin(foodPulse);
        float fx = food.x * GRID + GRID / 2f;
        float fy = 50 + food.y * GRID + GRID / 2f;

        // Outer glow
        float[] dist = {0f, 1f};
        Color[] cs = {new Color(255, 0, 144, 80), new Color(0, 0, 0, 0)};
        RadialGradientPaint grd = new RadialGradientPaint(new Point2D.Float(fx, fy), GRID, dist, cs);
        g.setPaint(grd);
        g.fillOval((int)(fx - GRID), (int)(fy - GRID), GRID * 2, GRID * 2);

        // Glow ring
        g.setPaint(null);
        g.setColor(new Color(255, 0, 144, clamp((0.3 + 0.3 * pulse) * 255)));
        g.setStroke(new BasicStroke(2));
        double ringR = GRID / 2.0 + 4 * pulse;
        g.drawOval((int)(fx - ringR), (int)(fy - ringR), (int)(ringR * 2), (int)(ringR * 2));
        g.setStroke(new BasicStroke(1));

        // Planet body
        float[] dist2 = {0f, 0.5f, 1f};
        Color[] cs2 = {new Color(255, 102, 204), PINK, new Color(136, 0, 68)};
        RadialGradientPaint pGrd = new RadialGradientPaint(
                new Point2D.Float(fx - 2, fy - 2), GRID / 2f - 1, dist2, cs2);
        g.setPaint(pGrd);
        int pr = GRID / 2 - 2;
        g.fillOval((int)(fx - pr), (int)(fy - pr), pr * 2, pr * 2);
        g.setPaint(null);

        // Sparkles
        for (int i = 0; i < 4; i++) {
            double angle = foodPulse + i * Math.PI / 2;
            double dist3 = GRID / 2.0 + 6 + 3 * Math.sin(foodPulse * 2);
            double sx = fx + Math.cos(angle) * dist3;
            double sy = fy + Math.sin(angle) * dist3;
            double spAlpha = 0.5 + 0.5 * Math.sin(angle);
            g.setColor(new Color(255, 0, 144, clamp((0.5 + 0.5 * Math.sin(angle)) * 255)));
            g.fillOval((int)(sx - 2), (int)(sy - 2), 4, 4);
        }
    }

    void drawParticles(Graphics2D g) {
        for (Particle p : particles) {
            int alpha = clamp(p.life * 255);
            int r = p.color.getRed(), gr = p.color.getGreen(), b = p.color.getBlue();
            g.setColor(new Color(r, gr, b, alpha));
            double r2 = p.size * p.life;
            g.fillOval((int)(p.x - r2), (int)(p.y - r2), (int)(r2 * 2), (int)(r2 * 2));
        }
    }

    void drawPaused(Graphics2D g) {
        g.setColor(new Color(2, 2, 15, 160));
        g.fillRect(0, 50, W, H);
        g.setFont(new Font("Courier New", Font.BOLD, 36));
        g.setColor(CYAN);
        String txt = "PAUSED";
        int tw = g.getFontMetrics().stringWidth(txt);
        g.drawString(txt, W / 2 - tw / 2, 50 + H / 2);
        g.setFont(new Font("Courier New", Font.PLAIN, 13));
        g.setColor(new Color(255, 255, 255, 100));
        String sub = "PRESS P TO RESUME";
        g.drawString(sub, W / 2 - g.getFontMetrics().stringWidth(sub) / 2, 50 + H / 2 + 30);
    }

    void drawStartScreen(Graphics2D g) {
        g.setColor(new Color(2, 2, 15, 200));
        g.fillRect(0, 50, W, H);

        // Title
        drawGlowText(g, "COSMIC SERPENT", W / 2, 50 + H / 2 - 100,
                new Font("Courier New", Font.BOLD, 36), CYAN);

        g.setFont(new Font("Courier New", Font.PLAIN, 13));
        g.setColor(new Color(255, 255, 255, 130));
        drawCenteredText(g, "NAVIGATE THROUGH THE COSMOS", W / 2, 50 + H / 2 - 45);
        drawCenteredText(g, "COLLECT STAR ENERGY", W / 2, 50 + H / 2 - 25);

        drawButton(g, "LAUNCH →", W / 2, 50 + H / 2 + 30);

        g.setFont(new Font("Courier New", Font.PLAIN, 11));
        g.setColor(new Color(255, 255, 255, 80));
        drawCenteredText(g, "↑↓←→ or WASD to move  |  P = Pause  |  ESC = Quit", W / 2, 50 + H / 2 + 100);
    }

    void drawGameOver(Graphics2D g) {
        g.setColor(new Color(2, 2, 15, 200));
        g.fillRect(0, 50, W, H);

        drawGlowText(g, "DESTROYED", W / 2, 50 + H / 2 - 80,
                new Font("Courier New", Font.BOLD, 40), PINK);

        g.setFont(new Font("Courier New", Font.BOLD, 18));
        g.setColor(GOLD);
        drawCenteredText(g, "SCORE: " + score + "   LEVEL: " + level, W / 2, 50 + H / 2 - 25);

        if (newRecord) {
            g.setColor(GOLD);
            g.setFont(new Font("Courier New", Font.BOLD, 16));
            drawCenteredText(g, "★ NEW RECORD ★", W / 2, 50 + H / 2 + 10);
        }

        drawButton(g, "RETRY →", W / 2, 50 + H / 2 + 55);
    }

    void drawButton(Graphics2D g, String text, int cx, int cy) {
        int bw = 180, bh = 40;
        int bx = cx - bw / 2, by = cy - bh / 2;

        // Background
        g.setColor(new Color(0, 255, 247, 20));
        g.fillRoundRect(bx, by, bw, bh, 6, 6);
        // Border
        g.setColor(new Color(0, 255, 247, 180));
        g.setStroke(new BasicStroke(1.5f));
        g.drawRoundRect(bx, by, bw, bh, 6, 6);
        g.setStroke(new BasicStroke(1));
        // Text
        g.setFont(new Font("Courier New", Font.BOLD, 16));
        g.setColor(CYAN);
        int tw = g.getFontMetrics().stringWidth(text);
        g.drawString(text, cx - tw / 2, cy + 6);
    }

    void drawGlowText(Graphics2D g, String text, int cx, int cy, Font font, Color color) {
        g.setFont(font);
        FontMetrics fm = g.getFontMetrics();
        int tw = fm.stringWidth(text);
        int tx = cx - tw / 2;
        // Glow layers
        for (int i = 8; i > 0; i -= 2) {
            g.setColor(new Color(color.getRed(), color.getGreen(), color.getBlue(), 20));
            g.drawString(text, tx - i/2, cy + i/2);
            g.drawString(text, tx + i/2, cy - i/2);
        }
        g.setColor(color);
        g.drawString(text, tx, cy);
    }

    void drawCenteredText(Graphics2D g, String text, int cx, int cy) {
        FontMetrics fm = g.getFontMetrics();
        g.drawString(text, cx - fm.stringWidth(text) / 2, cy);
    }

    void drawFooter(Graphics2D g) {
        int fy = H + 50;
        g.setColor(new Color(0, 255, 247, 20));
        g.drawLine(0, fy, W, fy);

        g.setFont(new Font("Courier New", Font.PLAIN, 11));
        g.setColor(new Color(191, 0, 255, 180));
        String lvl = getLevelName();
        g.drawString(lvl, W / 2 - g.getFontMetrics().stringWidth(lvl) / 2, fy + 22);

        g.setColor(new Color(255, 255, 255, 60));
        String hint = "WASD: MOVE   P: PAUSE   ESC: QUIT   ENTER: START";
        g.drawString(hint, W / 2 - g.getFontMetrics().stringWidth(hint) / 2, fy + 48);
    }
}