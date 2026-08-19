import java.awt.*;
import java.awt.event.*;
import java.util.*;
import java.util.List;
import javax.swing.*;

public class CubeBreaker extends JFrame {
    private static final int SIZE = 10;
    private static final int BOMB_COUNT = 25;
    private static final int RADIUS = 3;

    private boolean[][][] blocks = new boolean[SIZE][SIZE][SIZE];
    private boolean[][][] bombs = new boolean[SIZE][SIZE][SIZE];
    private boolean[][][] visited; // Для предотвращения зацикливания при цепной реакции
    private int moves = 0;

    private double yaw = 0.5, pitch = 0.5;
    private int lastMouseX, lastMouseY;
    private boolean dragging = false;

    private List<Face> visibleFaces = new ArrayList<>();
    private JPanel panel;

    // Цвета граней: 0 - обычный блок, 1 - бомба. 6 оттенков для 6 сторон.
    private Color[][] cols = {
            {new Color(100,100,150), new Color(150,150,200), new Color(100,150,100), new Color(150,200,150), new Color(150,100,100), new Color(200,150,150)},
            {new Color(150,20,20), new Color(255,50,50), new Color(120,10,10), new Color(200,30,30), new Color(180,40,10), new Color(255,80,40)}
    };

    public CubeBreaker() {
        setTitle("Cube Breaker - Moves: 0");
        setSize(800, 600);
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setLocationRelativeTo(null);

        initBlocks();
        placeBombs();

        panel = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                render(g);
            }
        };
        panel.setBackground(new Color(30, 30, 40));
        add(panel);

        // Обработка мыши: ЛКМ для разрушения, ПКМ для вращения
        panel.addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                lastMouseX = e.getX();
                lastMouseY = e.getY();
                if (SwingUtilities.isRightMouseButton(e)) {
                    dragging = true;
                } else if (SwingUtilities.isLeftMouseButton(e)) {
                    handleClick(e.getX(), e.getY());
                }
            }
            @Override
            public void mouseReleased(MouseEvent e) { dragging = false; }
        });

        panel.addMouseMotionListener(new MouseMotionAdapter() {
            @Override
            public void mouseDragged(MouseEvent e) {
                if (dragging) {
                    yaw += (e.getX() - lastMouseX) * 0.01;
                    pitch += (e.getY() - lastMouseY) * 0.01;
                    lastMouseX = e.getX();
                    lastMouseY = e.getY();
                    panel.repaint();
                }
            }
        });

        setVisible(true);
    }

    private void initBlocks() {
        for (int x = 0; x < SIZE; x++)
            for (int y = 0; y < SIZE; y++)
                for (int z = 0; z < SIZE; z++)
                    blocks[x][y][z] = true;
    }

    private void placeBombs() {
        Random rnd = new Random();
        int placed = 0;
        while (placed < BOMB_COUNT) {
            int x = rnd.nextInt(SIZE), y = rnd.nextInt(SIZE), z = rnd.nextInt(SIZE);
            if (!bombs[x][y][z]) {
                bombs[x][y][z] = true;
                placed++;
            }
        }
    }

    private void handleClick(int mx, int my) {
        // Ищем с конца списка, так как в конце лежат ближайшие к камере грани
        for (int i = visibleFaces.size() - 1; i >= 0; i--) {
            Face f = visibleFaces.get(i);
            Polygon poly = new Polygon(f.px, f.py, 4);
            if (poly.contains(mx, my)) {
                breakBlock(f.bx, f.by, f.bz);
                return;
            }
        }
    }

    private void breakBlock(int x, int y, int z) {
        if (!blocks[x][y][z]) return;
        moves++;
        setTitle("Cube Breaker - Moves: " + moves);

        if (bombs[x][y][z]) {
            visited = new boolean[SIZE][SIZE][SIZE];
            detonate(x, y, z);
        } else {
            blocks[x][y][z] = false;
        }
        checkWin();
        repaint();
    }

    // Рекурсивная обработка взрыва и цепной реакции (Чебышёвское расстояние)
    private void detonate(int x, int y, int z) {
        if (x < 0 || x >= SIZE || y < 0 || y >= SIZE || z < 0 || z >= SIZE) return;
        if (!blocks[x][y][z] || visited[x][y][z]) return;

        visited[x][y][z] = true;
        boolean wasBomb = bombs[x][y][z];
        blocks[x][y][z] = false; // Блок уничтожается

        if (wasBomb) {
            // Взрыв бомбы затрагивает кубическую область радиуса RADIUS
            for (int dx = -RADIUS; dx <= RADIUS; dx++)
                for (int dy = -RADIUS; dy <= RADIUS; dy++)
                    for (int dz = -RADIUS; dz <= RADIUS; dz++)
                        detonate(x + dx, y + dy, z + dz);
        }
    }

    private void checkWin() {
        int rem = 0;
        for (int x = 0; x < SIZE; x++)
            for (int y = 0; y < SIZE; y++)
                for (int z = 0; z < SIZE; z++)
                    if (blocks[x][y][z]) rem++;
        if (rem == 0) JOptionPane.showMessageDialog(this, "Победа! Ходов: " + moves);
    }

    // Математика 3D: вращение и перспективная проекция
    private double[] project(double x, double y, double z, double cx, double sx, double cy, double sy, int w, int h) {
        double x1 = x * cx - z * sx;
        double z1 = x * sx + z * cx;
        double y1 = y * cy - z1 * sy;
        double z2 = y * sy + z1 * cy;
        double scale = 600 / (z2 + 20); // 20 - удаление камеры
        return new double[]{x1 * scale + w / 2.0, y1 * scale + h / 2.0, z2};
    }

    private void render(Graphics g) {
        Graphics2D g2 = (Graphics2D) g;
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        List<Face> faces = new ArrayList<>();
        double hSize = 0.45; // Половина размера блока (0.9 оставляет зазоры между кубами)
        // Индексы вершин для 6 граней куба
        int[][] fDef = {{0,1,2,3}, {4,5,6,7}, {0,4,7,3}, {5,1,2,6}, {0,1,5,4}, {3,2,6,7}};
        int w = panel.getWidth() > 0 ? panel.getWidth() : 800;
        int h = panel.getHeight() > 0 ? panel.getHeight() : 600;

        double cx = Math.cos(yaw), sx = Math.sin(yaw);
        double cy = Math.cos(pitch), sy = Math.sin(pitch);

        for (int x = 0; x < SIZE; x++) {
            for (int y = 0; y < SIZE; y++) {
                for (int z = 0; z < SIZE; z++) {
                    if (!blocks[x][y][z]) continue;
                    double cX = x - 4.5, cY = y - 4.5, cZ = z - 4.5;
                    // 8 вершин куба
                    double[][] vs = {
                            {cX-hSize, cY-hSize, cZ-hSize}, {cX+hSize, cY-hSize, cZ-hSize},
                            {cX+hSize, cY+hSize, cZ-hSize}, {cX-hSize, cY+hSize, cZ-hSize},
                            {cX-hSize, cY-hSize, cZ+hSize}, {cX+hSize, cY-hSize, cZ+hSize},
                            {cX+hSize, cY+hSize, cZ+hSize}, {cX-hSize, cY+hSize, cZ+hSize}
                    };
                    for (int i = 0; i < 6; i++) {
                        boolean draw = false;
                        // Отрисовываем грань только если нет соседнего блока (оптимизация)
                        if (i == 0 && (z == 0 || !blocks[x][y][z-1])) draw = true;
                        if (i == 1 && (z == 9 || !blocks[x][y][z+1])) draw = true;
                        if (i == 2 && (x == 0 || !blocks[x-1][y][z])) draw = true;
                        if (i == 3 && (x == 9 || !blocks[x+1][y][z])) draw = true;
                        if (i == 4 && (y == 0 || !blocks[x][y-1][z])) draw = true;
                        if (i == 5 && (y == 9 || !blocks[x][y+1][z])) draw = true;

                        if (draw) {
                            Face f = new Face();
                            f.c = cols[bombs[x][y][z] ? 1 : 0][i];
                            f.bx = x; f.by = y; f.bz = z;
                            f.z = 0;
                            for (int j = 0; j < 4; j++) {
                                double[] p = project(vs[fDef[i][j]][0], vs[fDef[i][j]][1], vs[fDef[i][j]][2], cx, sx, cy, sy, w, h);
                                f.px[j] = (int) Math.round(p[0]);
                                f.py[j] = (int) Math.round(p[1]);
                                f.z += p[2];
                            }
                            f.z /= 4; // Средняя глубина грани
                            faces.add(f);
                        }
                    }
                }
            }
        }

        // Painter's algorithm: сортируем от дальних граней к ближним
        faces.sort((a, b) -> Double.compare(b.z, a.z));
        visibleFaces = faces;

        for (Face f : faces) {
            g2.setColor(f.c);
            g2.fillPolygon(f.px, f.py, 4);
            g2.setColor(Color.DARK_GRAY);
            g2.drawPolygon(f.px, f.py, 4);
        }
    }

    // Вспомогательный класс для хранения данных грани
    class Face {
        int[] px = new int[4];
        int[] py = new int[4];
        double z;
        Color c;
        int bx, by, bz;
    }
}