import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.Ellipse2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Random;
import javax.sound.sampled.*;

/**
 * GALACTIC DEFENSE - ENHANCED EDITION
 * - Improved HUD
 * - Boss every 3 levels
 * - Parallax planets
 * - Polished pause menu
 */
public class GalacticDefense extends JPanel implements Runnable, KeyListener {

    // --- Constants ---
    public static final int WIDTH = 800;
    public static final int HEIGHT = 600;
    public static final String TITLE = "GALACTIC DEFENSE: BOSS EDITION";

    // --- Game Loop ---
    private Thread thread;
    private boolean running = true;
    private final int FPS = 60;
    private long targetTime = 1000 / FPS;

    // --- Inputs ---
    private boolean left, right, shoot;

    // --- Game States ---
    private enum State { MENU, PLAYING, PAUSED, GAMEOVER }
    private State state = State.MENU;
    private int score = 0;
    private int level = 1;

    // --- Player Stats ---
    private int playerHealth = 100;
    private int maxHealth = 100;

    // --- Assets ---
    private BufferedImage playerSprite, alienSprite1, alienSprite2, bossSprite;
    private BufferedImage puMultiSprite, puSpeedSprite, puHealthSprite;

    // --- Entities ---
    private Player player;
    private ArrayList<Alien> aliens;
    private Boss boss;
    private boolean bossActive = false;
    private ArrayList<Bullet> bullets;
    private ArrayList<Particle> particles;
    private ArrayList<PowerUp> powerups;
    private ArrayList<Star> stars;
    private ArrayList<Planet> planets;

    // --- Audio ---
    private SoundSynthesizer soundSystem;

    public GalacticDefense() {
        setPreferredSize(new Dimension(WIDTH, HEIGHT));
        setFocusable(true);
        requestFocus();
        addKeyListener(this);
    }

    public void addNotify() {
        super.addNotify();
        if (thread == null) {
            thread = new Thread(this);
            thread.start();
        }
    }

    private void init() {
        generateAssets();
        soundSystem = new SoundSynthesizer();
        aliens = new ArrayList<>();
        bullets = new ArrayList<>();
        particles = new ArrayList<>();
        powerups = new ArrayList<>();
        stars = new ArrayList<>();
        planets = new ArrayList<>();

        for (int i = 0; i < 100; i++) stars.add(new Star());

        planets.add(new Planet());
        planets.add(new Planet());

        resetLevel();
    }

    private void resetLevel() {
        player = new Player();
        bullets.clear();
        powerups.clear();
        aliens.clear();
        boss = null;
        bossActive = false;

        if (level % 3 == 0) {
            bossActive = true;
            boss = new Boss(level);
        } else {
            int rows = 3 + (level / 2);
            int cols = 6 + (level / 2);
            rows = Math.min(rows, 7);
            cols = Math.min(cols, 10);

            for(int r = 0; r < rows; r++) {
                for(int c = 0; c < cols; c++) {
                    aliens.add(new Alien(50 + c * 55, 60 + r * 45, r % 2));
                }
            }
        }
    }

    // -----------------------------------------------------------------
    //                       ASSET GENERATION
    // -----------------------------------------------------------------
    private void generateAssets() {
        playerSprite = createPixelGraphics(new String[]{
            "   G   ", "  GCG  ", " GCGGG ", "GGGCGGG", "G G G G"
        }, Color.GREEN, Color.CYAN, 4);

        alienSprite1 = createPixelGraphics(new String[]{
            "  M M  ", " MMMMM ", "MM D MM", "M MMM M", " M   M "
        }, Color.MAGENTA, Color.BLACK, 4);

        alienSprite2 = createPixelGraphics(new String[]{
            "   O   ", " OOOOO ", "OO D OO", "OOOOOOO", "O O O O"
        }, Color.ORANGE, Color.BLACK, 4);

        bossSprite = createPixelGraphics(new String[]{
            "  RRRRR  ",
            " RRRRRRR ",
            "RRRRYRRRR",
            "RRYYYYRRR",
            " RRRRRRR ",
            "  R   R  ",
            " R     R "
        }, Color.RED, Color.YELLOW, 8);

        puMultiSprite = createTextSprite("M", Color.YELLOW);
        puSpeedSprite = createTextSprite("S", Color.CYAN);
        puHealthSprite = createTextSprite("H", Color.RED);
    }

    private BufferedImage createTextSprite(String txt, Color c) {
        BufferedImage img = new BufferedImage(20, 20, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setColor(c);
        g.drawRect(0, 0, 19, 19);
        g.setFont(new Font("Arial", Font.BOLD, 14));
        g.drawString(txt, 5, 15);
        g.dispose();
        return img;
    }

    private BufferedImage createPixelGraphics(String[] map, Color main, Color accent, int scale) {
        int w = map[0].length();
        int h = map.length;
        BufferedImage img = new BufferedImage(w * scale, h * scale, BufferedImage.TYPE_INT_ARGB);

        Graphics2D g = img.createGraphics();
        for(int y = 0; y < h; y++) {
            for(int x = 0; x < w; x++) {
                char c = map[y].charAt(x);
                if (c != ' ') {
                    g.setColor((c == 'G' || c == 'M' || c == 'O' || c == 'R') ? main : accent);
                    g.fillRect(x * scale, y * scale, scale, scale);
                }
            }
        }
        g.dispose();
        return img;
    }

    // -----------------------------------------------------------------
    //                           GAME LOOP
    // -----------------------------------------------------------------
    public void run() {
        init();
        long start, elapsed, wait;

        while (running) {
            start = System.nanoTime();
            update();
            repaint();
            elapsed = System.nanoTime() - start;
            wait = targetTime - elapsed / 1_000_000;
            if (wait < 0) wait = 5;

            try { Thread.sleep(wait); } catch (Exception ignored) {}
        }
    }

    private void update() {
        if (state == State.PAUSED) return;

        if (state == State.MENU) {
            if (shoot) {
                state = State.PLAYING;
                score = 0;
                level = 1;
                playerHealth = 100;
                resetLevel();
            }
            return;
        }

        if (state == State.GAMEOVER) {
            if (shoot) state = State.MENU;
            return;
        }

        // Background updates
        for (Star s : stars) s.update();
        for (Planet p : planets) p.update();

        // Player
        player.update();

        // Bullets
        for (int i = 0; i < bullets.size(); i++) {
            Bullet b = bullets.get(i);
            b.update();
            if (b.remove) { bullets.remove(i); i--; }
        }

        // Boss or Aliens
        if (bossActive && boss != null) {
            boss.update();
            if (boss.dead) {
                bossActive = false;
                spawnParticles(boss.x + boss.width/2, boss.y + boss.height/2, Color.RED, 50);
                soundSystem.playExplosion();
                score += 1000;
                level++;
                resetLevel();
            }
        } else {
            if (aliens.isEmpty()) {
                level++;
                resetLevel();
            }
            boolean hitEdge = false;
            Random r = new Random();

            for (Alien a : aliens) {
                a.update();

                if (a.x <= 0 || a.x >= WIDTH - a.width)
                    hitEdge = true;

                if (r.nextInt(1000) < 2 + level)
                    bullets.add(new Bullet(a.x + a.width/2, a.y + a.height, false));
            }
            if (hitEdge) {
                for (Alien a : aliens) {
                    a.dx = -a.dx;
                    a.y += 20;
                }
            }
        }

        // Powerups
        for (int i = 0; i < powerups.size(); i++) {
            PowerUp p = powerups.get(i);
            p.update();
            if (p.getBounds().intersects(player.getBounds())) {
                soundSystem.playPowerup();
                if (p.type == 0) player.enableMultiShot();
                if (p.type == 1) player.enableSpeed();
                if (p.type == 2) playerHealth = Math.min(maxHealth, playerHealth + 25);
                powerups.remove(i);
                i--;
            }
        }

        // Particles
        for (int i = 0; i < particles.size(); i++) {
            particles.get(i).update();
            if (particles.get(i).alpha <= 0) { particles.remove(i); i--; }
        }

        checkCollisions();

        if (playerHealth <= 0)
            state = State.GAMEOVER;
    }

    // -----------------------------------------------------------------
    //                          COLLISIONS
    // -----------------------------------------------------------------
    private void checkCollisions() {
        for (int i = 0; i < bullets.size(); i++) {
            Bullet b = bullets.get(i);

            if (b.isPlayer) {
                // Player hitting Boss
                if (bossActive && boss != null && b.getBounds().intersects(boss.getBounds())) {
                    spawnParticles(b.x, b.y, Color.RED, 5);
                    boss.hit();
                    bullets.remove(i); i--;
                    continue;
                }

                // Player hitting aliens
                if (!bossActive) {
                    for (int j = 0; j < aliens.size(); j++) {
                        Alien a = aliens.get(j);
                        if (b.getBounds().intersects(a.getBounds())) {
                            spawnParticles(a.x + a.width/2, a.y + a.height/2, Color.MAGENTA, 15);
                            soundSystem.playExplosion();
                            if (Math.random() < 0.1)
                                powerups.add(new PowerUp(a.x, a.y));
                            aliens.remove(j);
                            bullets.remove(i);
                            score += 10;
                            i--;
                            break;
                        }
                    }
                }
            } else {
                if (b.getBounds().intersects(player.getBounds())) {
                    spawnParticles(player.x + player.width/2, player.y + player.height/2, Color.GREEN, 10);
                    soundSystem.playExplosion();
                    player.hit(10);
                    bullets.remove(i);
                    i--;
                }
            }
        }
    }

    private void spawnParticles(double x, double y, Color c, int count) {
        for (int i = 0; i < count; i++)
            particles.add(new Particle(x, y, c));
    }

    // -----------------------------------------------------------------
    //                          RENDERING
    // -----------------------------------------------------------------
    public void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g;

        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        GradientPaint gp = new GradientPaint(0, 0, new Color(5, 5, 20), 0, HEIGHT, new Color(0, 0, 10));
        g2.setPaint(gp);
        g2.fillRect(0, 0, WIDTH, HEIGHT);

        for (Planet p : planets) p.draw(g2);
        for (Star s : stars) s.draw(g2);

        if (state == State.PLAYING || state == State.PAUSED) {
            player.draw(g2);
            for (Alien a : aliens) a.draw(g2);
            if (bossActive && boss != null) boss.draw(g2);
            for (Bullet b : bullets) b.draw(g2);
            for (Particle p : particles) p.draw(g2);
            for (PowerUp pu : powerups) pu.draw(g2);

            drawHUD(g2);

            if (state == State.PAUSED) {
                g2.setColor(new Color(0, 0, 0, 180));
                g2.fillRect(0, 0, WIDTH, HEIGHT);
                drawCenteredString(g2, "PAUSED", HEIGHT/2 - 40, 60, Color.WHITE);
                drawCenteredString(g2, "[SPACE] Resume", HEIGHT/2 + 20, 22, Color.LIGHT_GRAY);
                drawCenteredString(g2, "[M] Return to Menu", HEIGHT/2 + 50, 22, Color.GRAY);
            }
        }
        else if (state == State.MENU) {
            drawCenteredString(g2, TITLE, HEIGHT/3, 42, Color.CYAN);
            drawCenteredString(g2, "Press SPACE to Start", HEIGHT/2, 22, Color.WHITE);
        }
        else if (state == State.GAMEOVER) {
            drawCenteredString(g2, "GAME OVER", HEIGHT/3, 50, Color.RED);
            drawCenteredString(g2, "Score: " + score, HEIGHT/2, 28, Color.WHITE);
            drawCenteredString(g2, "Press SPACE to Restart", HEIGHT/2 + 60, 22, Color.GRAY);
        }
    }

    private void drawHUD(Graphics2D g2) {
        g2.setColor(Color.WHITE);
        g2.setFont(new Font("Monospaced", Font.BOLD, 16));
        g2.drawString("SCORE: " + score, 20, 30);
        g2.drawString("LEVEL: " + level, 20, 50);

        // --- Improved Health Bar ---
        int barX = WIDTH - 230;
        int barY = 20;
        int barW = 200;
        int barH = 20;

        double pct = playerHealth / (double) maxHealth;

        Color hpColor =
                pct > 0.6 ? new Color(0, 220, 0) :
                pct > 0.3 ? new Color(255, 180, 0) :
                            new Color(255, 50, 50);

        g2.setColor(Color.DARK_GRAY);
        g2.fillRoundRect(barX, barY, barW, barH, 10, 10);

        g2.setPaint(new GradientPaint(barX, barY, hpColor, barX + barW, barY + barH, hpColor.darker()));
        g2.fillRoundRect(barX, barY, (int)(barW * pct), barH, 10, 10);

        g2.setColor(Color.WHITE);
        g2.drawRoundRect(barX, barY, barW, barH, 10, 10);
        g2.drawString("HP: " + playerHealth + "/" + maxHealth, barX - 5, barY + 35);

        // Boss health bar
        if (bossActive && boss != null) {
            int bw = 400;
            int bx = (WIDTH - bw) / 2;
            int by = 80;

            double pct2 = boss.hp / (double) boss.maxHp;

            g2.setColor(Color.RED.darker());
            g2.fillRect(bx, by, bw, 10);

            g2.setColor(Color.RED);
            g2.fillRect(bx, by, (int)(bw * pct2), 10);

            g2.setColor(Color.WHITE);
            g2.drawRect(bx, by, bw, 10);

            drawCenteredString(g2, "MOTHERSHIP WARNING", 70, 16, Color.RED);
        }
    }

    private void drawCenteredString(Graphics2D g, String text, int y, int size, Color color) {
        g.setColor(color);
        g.setFont(new Font("Arial", Font.BOLD, size));
        FontMetrics fm = g.getFontMetrics();
        g.drawString(text, (WIDTH - fm.stringWidth(text)) / 2, y);
    }

    // -----------------------------------------------------------------
    //                            INPUT
    // -----------------------------------------------------------------
    public void keyPressed(KeyEvent e) {
        int k = e.getKeyCode();

        if (k == KeyEvent.VK_LEFT) left = true;
        if (k == KeyEvent.VK_RIGHT) right = true;
        if (k == KeyEvent.VK_SPACE) shoot = true;

        if (k == KeyEvent.VK_P || k == KeyEvent.VK_ESCAPE) {
            if (state == State.PLAYING) state = State.PAUSED;
            else if (state == State.PAUSED) state = State.PLAYING;
        }

        if (state == State.PAUSED && k == KeyEvent.VK_SPACE) state = State.PLAYING;
        if (state == State.PAUSED && k == KeyEvent.VK_M) state = State.MENU;
    }

    public void keyReleased(KeyEvent e) {
        int k = e.getKeyCode();
        if (k == KeyEvent.VK_LEFT) left = false;
        if (k == KeyEvent.VK_RIGHT) right = false;
        if (k == KeyEvent.VK_SPACE) shoot = false;
    }

    public void keyTyped(KeyEvent e) {}

    // -----------------------------------------------------------------
    //                     ENTITY INNER CLASSES
    // -----------------------------------------------------------------

    // --------------------------- BOSS ---------------------------
    class Boss {
        double x, y, dx;
        int width, height;
        int hp, maxHp;
        long lastShot;
        boolean dead = false;

        public Boss(int levelDifficulty) {
            width = bossSprite.getWidth();
            height = bossSprite.getHeight();
            x = WIDTH / 2 - width / 2;
            y = 80;
            dx = 2.5 + (levelDifficulty * 0.5);

            maxHp = 60 + levelDifficulty * 20;
            hp = maxHp;
        }

        public void update() {
            x += dx;
            if (x <= 0 || x + width >= WIDTH) dx = -dx;

            long t = System.currentTimeMillis();

            // Pattern A – single cannon
            if (t - lastShot > 900) {
                bullets.add(new Bullet(x + width / 2, y + height, false));
                lastShot = t;
            }

            // Pattern B – left/right cannons
            if (t % 2000 < 50) {
                bullets.add(new Bullet(x + 20, y + height, false, -2));
                bullets.add(new Bullet(x + width - 20, y + height, false, 2));
            }

            // Pattern C – random spread
            if (Math.random() < 0.01 + (0.002 * (level / 2))) {
                bullets.add(new Bullet(
                        x + (Math.random() * width),
                        y + height,
                        false,
                        (Math.random() * 2) - 1
                ));
            }
        }

        public void hit() {
            hp--;
            if (hp <= 0) dead = true;
        }

        public void draw(Graphics2D g) {
            g.drawImage(bossSprite, (int)x, (int)y, null);
        }

        public Rectangle getBounds() {
            return new Rectangle((int)x, (int)y, width, height);
        }
    }

    // --------------------------- PLAYER ---------------------------
    class Player {
        double x, y;
        int width, height;
        int speed = 5;
        long lastShot;
        long powerUpTime;
        boolean multiShot = false;

        public Player() {
            width = playerSprite.getWidth();
            height = playerSprite.getHeight();
            x = WIDTH / 2 - width / 2;
            y = HEIGHT - 80;
        }

        public void update() {
            if (left) x -= speed;
            if (right) x += speed;
            if (x < 0) x = 0;
            if (x > WIDTH - width) x = WIDTH - width;

            long now = System.currentTimeMillis();

            if (shoot && now - lastShot > 250) {
                soundSystem.playShoot();
                bullets.add(new Bullet(x + width / 2, y, true));
                if (multiShot) {
                    bullets.add(new Bullet(x, y + 10, true, -1));
                    bullets.add(new Bullet(x + width, y + 10, true, 1));
                }
                lastShot = now;
            }

            if (now > powerUpTime) {
                multiShot = false;
                speed = 5;
            }
        }

        public void hit(int dmg) {
            playerHealth -= dmg;
        }

        public void enableMultiShot() {
            multiShot = true;
            powerUpTime = System.currentTimeMillis() + 5000;
        }

        public void enableSpeed() {
            speed = 8;
            powerUpTime = System.currentTimeMillis() + 5000;
        }

        public void draw(Graphics2D g) {
            g.drawImage(playerSprite, (int)x, (int)y, null);
            if (multiShot) {
                g.setColor(new Color(255, 255, 0, 100));
                g.drawOval((int)x - 5, (int)y - 5, width + 10, height + 10);
            }
        }

        public Rectangle getBounds() {
            return new Rectangle((int)x, (int)y, width, height);
        }
    }

    // --------------------------- PLANET ---------------------------
    class Planet {
        double x, y, speedY, speedX;
        int size;
        Color c1, c2;

        public Planet() {
            reset();
            y = Math.random() * HEIGHT;
        }

        void reset() {
            size = 40 + new Random().nextInt(120);
            x = Math.random() * (WIDTH - size);
            y = -size - 200;

            speedY = 0.2 + Math.random() * 0.6;
            speedX = (Math.random() - 0.5) * 0.15;

            c1 = new Color(80 + new Random().nextInt(150),
                    40 + new Random().nextInt(60),
                    120 + new Random().nextInt(100));
            c2 = new Color(10, 10, 30);
        }

        public void update() {
            y += speedY;
            x += speedX;
            if (y > HEIGHT + 300) reset();
        }

        public void draw(Graphics2D g) {
            g.setPaint(new GradientPaint((int)x, (int)y, c1, (int)x + size, (int)y + size, c2));
            g.fillOval((int)x, (int)y, size, size);
        }
    }

    // --------------------------- ALIEN ---------------------------
    class Alien {
        double x, y, dx = 2;
        int width, height, type;

        public Alien(int x, int y, int type) {
            this.x = x; this.y = y; this.type = type;
            this.width = alienSprite1.getWidth();
            this.height = alienSprite1.getHeight();
        }

        public void update() { x += dx; }
        public void draw(Graphics2D g) {
            g.drawImage(type == 0 ? alienSprite1 : alienSprite2, (int)x, (int)y, null);
        }
        public Rectangle getBounds() { return new Rectangle((int)x, (int)y, width, height); }
    }

    // --------------------------- BULLET ---------------------------
    class Bullet {
        double x, y, dx;
        boolean isPlayer, remove;

        public Bullet(double x, double y, boolean p) { this(x, y, p, 0); }
        public Bullet(double x, double y, boolean p, double dx) {
            this.x = x; this.y = y; this.isPlayer = p; this.dx = dx;
        }

        public void update() {
            y += isPlayer ? -8 : 5;
            x += dx;
            if (y < 0 || y > HEIGHT) remove = true;
        }

        public void draw(Graphics2D g) {
            g.setColor(isPlayer ? Color.YELLOW : Color.RED);
            g.fillOval((int)x - 4, (int)y - 4, 8, 8);
        }

        public Rectangle getBounds() {
            return new Rectangle((int)x - 4, (int)y - 4, 8, 8);
        }
    }

    // --------------------------- PARTICLE ---------------------------
    class Particle {
        double x, y, dx, dy;
        float alpha = 1.0f;
        Color c;

        public Particle(double x, double y, Color c) {
            this.x = x; this.y = y; this.c = c;
            dx = new Random().nextGaussian();
            dy = new Random().nextGaussian();
        }

        public void update() {
            x += dx;
            y += dy;
            alpha -= 0.03f;
        }

        public void draw(Graphics2D g) {
            if (alpha > 0) {
                g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alpha));
                g.setColor(c);
                g.fillRect((int)x, (int)y, 3, 3);
                g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 1f));
            }
        }
    }

    // --------------------------- POWERUP ---------------------------
    class PowerUp {
        double x, y;
        int type;

        public PowerUp(double x, double y) {
            this.x = x; this.y = y;
            type = new Random().nextInt(3);
        }

        public void update() { y += 2; }

        public void draw(Graphics2D g) {
            g.drawImage(type == 0 ? puMultiSprite : type == 1 ? puSpeedSprite : puHealthSprite,
                        (int)x, (int)y, null);
        }

        public Rectangle getBounds() { return new Rectangle((int)x, (int)y, 20, 20); }
    }

    // --------------------------- STAR ---------------------------
    class Star {
        double x, y, s;
        float sz;

        public Star() { reset(true); }

        void reset(boolean rY) {
            x = Math.random() * WIDTH;
            y = rY ? Math.random() * HEIGHT : 0;
            s = 0.5 + Math.random() * 3;
            sz = (float)(1 + Math.random() * 2);
        }

        public void update() {
            y += s;
            if (y > HEIGHT) reset(false);
        }

        public void draw(Graphics2D g) {
            float a = (float)(s / 4.0);
            if (a > 1f) a = 1f;
            g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, a));
            g.setColor(Color.WHITE);
            g.fillOval((int)x, (int)y, (int)sz, (int)sz);
            g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 1f));
        }
    }

    // --------------------------- SOUND ---------------------------
    class SoundSynthesizer {
        public void playShoot() { new Thread(() -> tone(400, 800, 100)).start(); }
        public void playExplosion() { new Thread(() -> noise(200)).start(); }
        public void playPowerup() {
            new Thread(() -> {
                tone(400, 600, 100);
                tone(600, 800, 100);
            }).start();
        }

        private void tone(int start, int end, int dur) {
            try {
                byte[] b = new byte[dur * 44];
                for (int i = 0; i < b.length; i++) {
                    double angle = i / (44100.0 / start) * 2 * Math.PI;
                    b[i] = (byte)(Math.sin(angle) * 80);
                    start += (end - start) / b.length;
                }
                play(b);
            } catch (Exception ignored) {}
        }

        private void noise(int dur) {
            try {
                byte[] b = new byte[dur * 44];
                new Random().nextBytes(b);
                play(b);
            } catch (Exception ignored) {}
        }

        private void play(byte[] b) throws LineUnavailableException {
            AudioFormat f = new AudioFormat(44100, 8, 1, true, false);
            SourceDataLine l = AudioSystem.getSourceDataLine(f);
            l.open(f);
            l.start();
            l.write(b, 0, b.length);
            l.drain();
            l.close();
        }
    }

    // -----------------------------------------------------------------
    //                            MAIN
    // -----------------------------------------------------------------
    public static void main(String[] args) {
        JFrame f = new JFrame(TITLE);
        GalacticDefense game = new GalacticDefense();
        f.add(game);
        f.pack();
        f.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        f.setLocationRelativeTo(null);
        f.setResizable(false);
        f.setVisible(true);
    }
}
