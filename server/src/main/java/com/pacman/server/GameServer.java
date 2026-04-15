package com.pacman.server;

import com.esotericsoftware.kryonet.Server;
import com.esotericsoftware.kryonet.Connection;
import com.esotericsoftware.kryonet.Listener;
import com.pacman.core.*;

import java.io.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class GameServer {
    private Server server;
    private GameState gameState;
    private Map<Integer, Connection> playerConnections;
    private Map<Integer, PlayerInput> playerInputs;
    private int nextPlayerId = 1;
    private List<int[]> spawnPoints;

    public GameServer() {
        server = new Server();
        gameState = new GameState();
        playerConnections = new ConcurrentHashMap<>();
        playerInputs = new ConcurrentHashMap<>();
        spawnPoints = new ArrayList<>();

        registerClasses();
        loadLevel("pacman_field.txt");
        startServer();
        startGameLoop();
    }

    private void registerClasses() {
        server.getKryo().register(GameState.class);
        server.getKryo().register(PacmanData.class);
        server.getKryo().register(PacmanData.Direction.class);
        server.getKryo().register(Wall.class);
        server.getKryo().register(PlayerInput.class);
        server.getKryo().register(PlayerIdMessage.class);
        server.getKryo().register(ArrayList.class);
        server.getKryo().register(ConcurrentHashMap.class);
        server.getKryo().register(HashMap.class);
        server.getKryo().register(HashSet.class);
        server.getKryo().register(int[].class);
        server.getKryo().register(String.class);
    }

    private void loadLevel(String filename) {
        try {
            BufferedReader reader = new BufferedReader(new FileReader(filename));
            String line;
            boolean readingWalls = false;
            boolean readingSpawnPoints = false;

            while ((line = reader.readLine()) != null) {
                if (line.startsWith("//")) continue;
                if (line.trim().isEmpty()) continue;

                if (line.equals("walls:")) {
                    readingWalls = true;
                    readingSpawnPoints = false;
                    continue;
                }

                if (line.equals("spawn_points:")) {
                    readingWalls = false;
                    readingSpawnPoints = true;
                    continue;
                }

                if (!readingWalls && !readingSpawnPoints) {
                    String[] size = line.split(";");
                    if (size.length == 2) {
                        gameState.setWidth(Integer.parseInt(size[0]));
                        gameState.setHeight(Integer.parseInt(size[1]));
                    }
                    continue;
                }

                if (readingWalls) {
                    String[] coords = line.split(";");
                    if (coords.length == 2) {
                        int x = Integer.parseInt(coords[0]);
                        int y = Integer.parseInt(coords[1]);
                        gameState.getWalls().add(new Wall(x, y));
                    }
                }

                if (readingSpawnPoints) {
                    String[] coords = line.split(";");
                    if (coords.length == 2) {
                        int x = Integer.parseInt(coords[0]);
                        int y = Integer.parseInt(coords[1]);
                        spawnPoints.add(new int[]{x, y});
                        String dotKey = x + "," + y;
                        gameState.getEatenDots().add(dotKey);
                    }
                }
            }
            reader.close();

            if (spawnPoints.isEmpty()) {
                for (int x = 2; x < gameState.getWidth() - 2; x++) {
                    for (int y = 2; y < gameState.getHeight() - 2; y++) {
                        if (!isWall(x, y)) {
                            boolean isOccupied = false;
                            for (int[] existing : spawnPoints) {
                                if (existing[0] == x && existing[1] == y) {
                                    isOccupied = true;
                                    break;
                                }
                            }
                            if (!isOccupied) {
                                spawnPoints.add(new int[]{x, y});
                                String dotKey = x + "," + y;
                                gameState.getEatenDots().add(dotKey);
                                if (spawnPoints.size() >= 5) break;
                            }
                        }
                    }
                    if (spawnPoints.size() >= 5) break;
                }
            }

            System.out.println("Level loaded: " + gameState.getWidth() + "x" + gameState.getHeight());
            System.out.println("Walls: " + gameState.getWalls().size());
            System.out.println("Spawn points: " + spawnPoints.size());

        } catch (IOException e) {
            System.err.println("Error loading level: " + e.getMessage());
            createDefaultLevel();
        }
    }

    private void createDefaultLevel() {
        gameState.setWidth(23);
        gameState.setHeight(22);

        for (int x = 0; x < gameState.getWidth(); x++) {
            gameState.getWalls().add(new Wall(x, 0));
            gameState.getWalls().add(new Wall(x, gameState.getHeight() - 1));
        }
        for (int y = 0; y < gameState.getHeight(); y++) {
            gameState.getWalls().add(new Wall(0, y));
            gameState.getWalls().add(new Wall(gameState.getWidth() - 1, y));
        }

        int[][] defaultSpawns = {
            {11, 11}, {5, 5}, {17, 5}, {5, 17}, {17, 17}
        };

        for (int[] spawn : defaultSpawns) {
            if (!isWall(spawn[0], spawn[1])) {
                spawnPoints.add(spawn);
                String dotKey = spawn[0] + "," + spawn[1];
                gameState.getEatenDots().add(dotKey);
            }
        }

        if (spawnPoints.isEmpty()) {
            spawnPoints.add(new int[]{gameState.getWidth() / 2, gameState.getHeight() / 2});
        }
    }

    private void startServer() {
        server.getKryo().setRegistrationRequired(false);
        server.addListener(new Listener() {
            public void connected(Connection connection) {
                System.out.println("Player connected: " + connection.getID());

                int playerId = nextPlayerId++;
                int[] spawn = spawnPoints.get((playerId - 1) % spawnPoints.size());

                PacmanData pacman = new PacmanData(playerId, spawn[0], spawn[1]);
                pacman.setDirection(PacmanData.Direction.NONE);
                gameState.getPacmen().put(playerId, pacman);
                playerConnections.put(playerId, connection);

                PlayerIdMessage idMessage = new PlayerIdMessage(playerId);
                connection.sendTCP(idMessage);
                connection.sendTCP(gameState);
                System.out.println("Player " + playerId + " spawned at " + spawn[0] + "," + spawn[1]);
            }

            public void received(Connection connection, Object object) {
                if (object instanceof PlayerInput) {
                    PlayerInput input = (PlayerInput) object;
                    playerInputs.put(input.getPlayerId(), input);
                }
            }

            public void disconnected(Connection connection) {
                System.out.println("Player disconnected");
                Integer playerId = null;
                for (Map.Entry<Integer, Connection> entry : playerConnections.entrySet()) {
                    if (entry.getValue().equals(connection)) {
                        playerId = entry.getKey();
                        break;
                    }
                }
                if (playerId != null) {
                    gameState.getPacmen().remove(playerId);
                    playerConnections.remove(playerId);
                    playerInputs.remove(playerId);
                }
            }
        });

        try {
            server.bind(54555, 54777);
            server.start();
            System.out.println("Server started on port 54555");
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private void startGameLoop() {
        Thread gameLoop = new Thread(() -> {
            while (true) {
                update();
                broadcastState();
                try {
                    Thread.sleep(16);
                } catch (InterruptedException e) {
                    e.printStackTrace();
                }
            }
        });
        gameLoop.start();
    }

    private void update() {
        for (PacmanData pacman : gameState.getPacmen().values()) {
            PlayerInput input = playerInputs.get(pacman.getId());
            if (input == null) continue;

            int oldX = Math.round(pacman.getX());
            int oldY = Math.round(pacman.getY());

            updatePacmanMovement(pacman, input);

            int newX = Math.round(pacman.getX());
            int newY = Math.round(pacman.getY());

            if (oldX != newX || oldY != newY) {
                String dotKey = newX + "," + newY;
                if (!isWall(newX, newY) && !gameState.getEatenDots().contains(dotKey)) {
                    boolean isSpawnPoint = false;
                    for (int[] spawn : spawnPoints) {
                        if (spawn[0] == newX && spawn[1] == newY) {
                            isSpawnPoint = true;
                            break;
                        }
                    }
                    if (!isSpawnPoint) {
                        gameState.getEatenDots().add(dotKey);
                        System.out.println("Player " + pacman.getId() + " ate dot at " + dotKey);
                    }
                }
            }
        }
    }

    private void updatePacmanMovement(PacmanData pacman, PlayerInput input) {
        boolean up = input.isUp();
        boolean down = input.isDown();
        boolean left = input.isLeft();
        boolean right = input.isRight();

        // Режим бегания между стенами
        if (left && right && !up && !down) {
            handleHorizontalBounce(pacman);
            updateAnimation(pacman);
            return;
        }
        if (up && down && !left && !right) {
            handleVerticalBounce(pacman);
            updateAnimation(pacman);
            return;
        }

        // Режим движения с приоритетом вертикали
        boolean verticalPressed = up || down;
        boolean horizontalPressed = left || right;

        if (verticalPressed && horizontalPressed) {
            int dy = 0;
            if (up) dy = 1;
            else if (down) dy = -1;

            tryMove(pacman, 0, dy);
            if (!pacman.isMoving()) {
                int dx = left ? -1 : 1;
                tryMove(pacman, dx, 0);
            }
        } else if (verticalPressed) {
            int dy = 0;
            if (up) dy = 1;
            else if (down) dy = -1;
            tryMove(pacman, 0, dy);
        } else if (horizontalPressed) {
            int dx = left ? -1 : 1;
            tryMove(pacman, dx, 0);
        }

        updateAnimation(pacman);
    }

    private void updateAnimation(PacmanData pacman) {
        if (pacman.isMoving()) {
            float newX = pacman.getX();
            float newY = pacman.getY();
            int targetX = pacman.getTargetX();
            int targetY = pacman.getTargetY();

            float speed = 0.1f;
            if (Math.abs(newX - targetX) < speed && Math.abs(newY - targetY) < speed) {
                pacman.setX(targetX);
                pacman.setY(targetY);
                pacman.setMoving(false);
                pacman.setAnimationTime(0);
            } else {
                if (targetX > newX) pacman.setX(newX + speed);
                else if (targetX < newX) pacman.setX(newX - speed);
                if (targetY > newY) pacman.setY(newY + speed);
                else if (targetY < newY) pacman.setY(newY - speed);
                pacman.setAnimationTime(pacman.getAnimationTime() + 0.1f);
            }
        }
    }

    private void tryMove(PacmanData pacman, int dx, int dy) {
        int newX = Math.round(pacman.getX()) + dx;
        int newY = Math.round(pacman.getY()) + dy;

        if (!isWall(newX, newY)) {
            pacman.setTargetX(newX);
            pacman.setTargetY(newY);
            pacman.setMoving(true);

            if (dx == 1) {
                pacman.setDirection(PacmanData.Direction.RIGHT);
            } else if (dx == -1) {
                pacman.setDirection(PacmanData.Direction.LEFT);
            } else if (dy == 1) {
                pacman.setDirection(PacmanData.Direction.UP);
            } else if (dy == -1) {
                pacman.setDirection(PacmanData.Direction.DOWN);
            }
        }
    }

    private void handleHorizontalBounce(PacmanData pacman) {
        int currentX = Math.round(pacman.getX());
        int currentY = Math.round(pacman.getY());
        PacmanData.Direction dir = pacman.getDirection();

        // Если направление не задано, начинаем с RIGHT
        if (dir == PacmanData.Direction.NONE || dir == null) {
            dir = PacmanData.Direction.RIGHT;
            pacman.setDirection(dir);
        }

        // Пытаемся двигаться в текущем направлении
        int dx = (dir == PacmanData.Direction.RIGHT) ? 1 : -1;
        int newX = currentX + dx;

        if (!isWall(newX, currentY)) {
            // Можем двигаться дальше
            tryMove(pacman, dx, 0);
        } else {
            // Упираемся в стену — разворачиваемся
            PacmanData.Direction newDir = (dir == PacmanData.Direction.RIGHT)
                ? PacmanData.Direction.LEFT
                : PacmanData.Direction.RIGHT;
            pacman.setDirection(newDir);

            // В этом же кадре пробуем сделать шаг в новом направлении
            int newDx = (newDir == PacmanData.Direction.RIGHT) ? 1 : -1;
            if (!isWall(currentX + newDx, currentY)) {
                tryMove(pacman, newDx, 0);
            }
        }
    }

    private void handleVerticalBounce(PacmanData pacman) {
        int currentX = Math.round(pacman.getX());
        int currentY = Math.round(pacman.getY());
        PacmanData.Direction dir = pacman.getDirection();

        if (dir == PacmanData.Direction.NONE || dir == null) {
            dir = PacmanData.Direction.UP;
            pacman.setDirection(dir);
        }

        int dy = (dir == PacmanData.Direction.UP) ? 1 : -1;
        int newY = currentY + dy;

        if (!isWall(currentX, newY)) {
            tryMove(pacman, 0, dy);
        } else {
            PacmanData.Direction newDir = (dir == PacmanData.Direction.UP)
                ? PacmanData.Direction.DOWN
                : PacmanData.Direction.UP;
            pacman.setDirection(newDir);

            int newDy = (newDir == PacmanData.Direction.UP) ? 1 : -1;
            if (!isWall(currentX, currentY + newDy)) {
                tryMove(pacman, 0, newDy);
            }
        }
    }

    private boolean isWall(int x, int y) {
        for (Wall wall : gameState.getWalls()) {
            if (wall.getX() == x && wall.getY() == y) {
                return true;
            }
        }
        return false;
    }

    private void broadcastState() {
        for (Connection conn : server.getConnections()) {
            conn.sendTCP(gameState);
        }
    }

    public static void main(String[] args) {
        System.out.println("Pacman Game Server Starting...");
        new GameServer();
    }
}
