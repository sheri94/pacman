package com.pacman.client;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureAtlas;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.g2d.Animation;
import com.pacman.core.*;
import com.esotericsoftware.kryonet.Client;
import com.esotericsoftware.kryonet.Connection;
import com.esotericsoftware.kryonet.Listener;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.HashSet;
import java.util.Set;

public class PacmanClient extends ApplicationAdapter {
    private OrthographicCamera camera;
    private SpriteBatch batch;
    private Client client;
    private GameState currentState;
    private int playerId;

    private TextureAtlas gameAtlas;
    private Map<PacmanData.Direction, Animation<TextureRegion>> animations;
    private Map<PacmanData.Direction, TextureRegion> peaceFrames;  // Мирные позы для каждого направления
    private TextureRegion currentFrame;
    private TextureRegion wallTexture;
    private TextureRegion dotTexture;

    private float cellSize = 32;
    private float stateTime = 0;
    private float dotSize = 16;

    @Override
    public void create() {
        System.out.println("Pacman Client Starting...");
        System.out.println("Current directory: " + System.getProperty("user.dir"));

        camera = new OrthographicCamera();
        camera.setToOrtho(false, 736, 704);
        batch = new SpriteBatch();

        loadTexturesFromAtlas();
        setupAnimations();
        connectToServer();
    }

    private void loadTexturesFromAtlas() {
        try {
            java.io.File packFile = new java.io.File("PacMan.pack");
            java.io.File pngFile = new java.io.File("PacMan.png");

            System.out.println("PacMan.pack exists: " + packFile.exists());
            System.out.println("PacMan.png exists: " + pngFile.exists());

            if (!packFile.exists()) {
                System.err.println("PacMan.pack not found!");
                createFallbackTextures();
                return;
            }

            gameAtlas = new TextureAtlas(Gdx.files.absolute(packFile.getAbsolutePath()));
            System.out.println("Texture atlas loaded!");

            wallTexture = gameAtlas.findRegion("block");
            if (wallTexture != null) {
                System.out.println("Block texture loaded!");
            } else {
                System.err.println("Block texture not found!");
                createFallbackWallTexture();
            }

            dotTexture = gameAtlas.findRegion("bullet");
            if (dotTexture != null) {
                System.out.println("Bullet texture loaded!");
            } else {
                System.err.println("Bullet texture not found!");
                createFallbackDotTexture();
            }

        } catch (Exception e) {
            System.err.println("Error loading texture atlas: " + e.getMessage());
            e.printStackTrace();
            createFallbackTextures();
        }
    }

    private void createFallbackWallTexture() {
        Pixmap pixmap = new Pixmap(32, 32, Pixmap.Format.RGB888);
        pixmap.setColor(com.badlogic.gdx.graphics.Color.BLUE);
        pixmap.fill();
        Texture texture = new Texture(pixmap);
        wallTexture = new TextureRegion(texture);
        pixmap.dispose();
        System.out.println("Fallback wall texture created");
    }

    private void createFallbackDotTexture() {
        Pixmap pixmap = new Pixmap(8, 8, Pixmap.Format.RGB888);
        pixmap.setColor(com.badlogic.gdx.graphics.Color.WHITE);
        pixmap.fillCircle(4, 4, 3);
        Texture texture = new Texture(pixmap);
        dotTexture = new TextureRegion(texture);
        pixmap.dispose();
        System.out.println("Fallback dot texture created");
    }

    private void createFallbackTextures() {
        createFallbackWallTexture();
        createFallbackDotTexture();
    }

    private void setupAnimations() {
        animations = new HashMap<>();
        peaceFrames = new HashMap<>();

        if (gameAtlas != null) {
            TextureRegion[] baseFrames = new TextureRegion[3];
            baseFrames[0] = gameAtlas.findRegion("pacman", 0);
            baseFrames[1] = gameAtlas.findRegion("pacman", 1);
            baseFrames[2] = gameAtlas.findRegion("pacman", 2);

            if (baseFrames[0] != null) {
                System.out.println("Pacman animation frames loaded!");

                // Правое направление
                animations.put(PacmanData.Direction.RIGHT, new Animation<>(0.1f, baseFrames));
                // Мирная поза для правого направления
                TextureRegion rightPeace = gameAtlas.findRegion("pacman_peace", 0);
                if (rightPeace == null) rightPeace = baseFrames[0];
                peaceFrames.put(PacmanData.Direction.RIGHT, rightPeace);

                // Левое направление
                TextureRegion[] leftFrames = new TextureRegion[3];
                for (int i = 0; i < baseFrames.length; i++) {
                    leftFrames[i] = new TextureRegion(baseFrames[i]);
                    leftFrames[i].flip(true, false);
                }
                animations.put(PacmanData.Direction.LEFT, new Animation<>(0.1f, leftFrames));
                // Мирная поза для левого направления
                TextureRegion leftPeace = new TextureRegion(rightPeace);
                leftPeace.flip(true, false);
                peaceFrames.put(PacmanData.Direction.LEFT, leftPeace);

                // Верхнее направление (поворот на -90 градусов, чтобы смотреть вверх)
                TextureRegion[] upFrames = new TextureRegion[3];
                for (int i = 0; i < baseFrames.length; i++) {
                    upFrames[i] = rotateTextureRegionStatic(baseFrames[i], -90);  // Меняем 90 на -90
                    if (upFrames[i] == null) upFrames[i] = baseFrames[i];
                }
                animations.put(PacmanData.Direction.UP, new Animation<>(0.1f, upFrames));
                // Мирная поза для верхнего направления
                TextureRegion upPeace = rotateTextureRegionStatic(rightPeace, -90);  // Меняем 90 на -90
                peaceFrames.put(PacmanData.Direction.UP, upPeace != null ? upPeace : rightPeace);

                // Нижнее направление (поворот на 90 градусов, чтобы смотреть вниз)
                TextureRegion[] downFrames = new TextureRegion[3];
                for (int i = 0; i < baseFrames.length; i++) {
                    downFrames[i] = rotateTextureRegionStatic(baseFrames[i], 90);  // Меняем -90 на 90
                    if (downFrames[i] == null) downFrames[i] = baseFrames[i];
                }
                animations.put(PacmanData.Direction.DOWN, new Animation<>(0.1f, downFrames));
                // Мирная поза для нижнего направления
                TextureRegion downPeace = rotateTextureRegionStatic(rightPeace, 90);  // Меняем -90 на 90
                peaceFrames.put(PacmanData.Direction.DOWN, downPeace != null ? downPeace : rightPeace);

                currentFrame = peaceFrames.get(PacmanData.Direction.RIGHT);
                return;
            }
        }

        createFallbackAnimation();
    }

    // Статический метод поворота TextureRegion
    private TextureRegion rotateTextureRegionStatic(TextureRegion original, int degrees) {
        if (original == null) return null;

        Texture texture = original.getTexture();
        int originalWidth = original.getRegionWidth();
        int originalHeight = original.getRegionHeight();

        if (!texture.getTextureData().isPrepared()) {
            texture.getTextureData().prepare();
        }
        Pixmap originalPixmap = texture.getTextureData().consumePixmap();

        Pixmap regionPixmap = new Pixmap(originalWidth, originalHeight, Pixmap.Format.RGBA8888);
        regionPixmap.drawPixmap(originalPixmap, 0, 0, original.getRegionX(), original.getRegionY(), originalWidth, originalHeight);
        originalPixmap.dispose();

        Pixmap rotatedPixmap = new Pixmap(originalWidth, originalHeight, Pixmap.Format.RGBA8888);

        if (degrees == 90) {
            for (int x = 0; x < originalWidth; x++) {
                for (int y = 0; y < originalHeight; y++) {
                    int color = regionPixmap.getPixel(x, y);
                    rotatedPixmap.drawPixel(originalHeight - 1 - y, x, color);
                }
            }
        } else if (degrees == -90) {
            for (int x = 0; x < originalWidth; x++) {
                for (int y = 0; y < originalHeight; y++) {
                    int color = regionPixmap.getPixel(x, y);
                    rotatedPixmap.drawPixel(y, originalWidth - 1 - x, color);
                }
            }
        } else {
            rotatedPixmap.dispose();
            regionPixmap.dispose();
            return original;
        }

        regionPixmap.dispose();

        Texture rotatedTexture = new Texture(rotatedPixmap);
        rotatedPixmap.dispose();

        return new TextureRegion(rotatedTexture);
    }

    private void createFallbackAnimation() {
        System.out.println("Using fallback animation");
        Pixmap pixmap = new Pixmap(32, 32, Pixmap.Format.RGB888);
        pixmap.setColor(com.badlogic.gdx.graphics.Color.YELLOW);
        pixmap.fillCircle(16, 16, 14);

        pixmap.setColor(com.badlogic.gdx.graphics.Color.BLACK);
        pixmap.fillTriangle(16, 16, 28, 8, 28, 24);

        Texture texture = new Texture(pixmap);
        pixmap.dispose();

        TextureRegion region = new TextureRegion(texture);
        Animation<TextureRegion> anim = new Animation<>(0.1f, region);

        for (PacmanData.Direction dir : PacmanData.Direction.values()) {
            if (dir != PacmanData.Direction.NONE) {
                animations.put(dir, anim);
                peaceFrames.put(dir, region);
            }
        }
        currentFrame = region;
    }

    private void connectToServer() {
        client = new Client();
        registerClasses();

        // Настройка таймаутов
        client.getKryo().setRegistrationRequired(false);  // Не требовать регистрацию всех классов

        client.addListener(new Listener() {
            public void connected(Connection connection) {
                System.out.println("Connected to server!");
            }

            public void received(Connection connection, Object object) {
                if (object instanceof PlayerIdMessage) {
                    PlayerIdMessage msg = (PlayerIdMessage) object;
                    playerId = msg.getPlayerId();
                    System.out.println("My player ID: " + playerId);
                }
                else if (object instanceof GameState) {
                    currentState = (GameState) object;
//                    System.out.println("GameState received! Walls: " + currentState.getWalls().size() +
//                        ", Eaten dots: " + (currentState.getEatenDots() != null ? currentState.getEatenDots().size() : 0));
                }
            }

            public void disconnected(Connection connection) {
                System.out.println("Disconnected from server!");
            }
        });

        new Thread(() -> {
            try {
                client.start();
                // Увеличиваем таймауты
                client.connect(10000, "localhost", 54555, 54777);  // 10 секунд таймаут
                System.out.println("Client connected to server!");
            } catch (IOException e) {
                System.err.println("Failed to connect: " + e.getMessage());
                e.printStackTrace();
            }
        }).start();
    }

    private void registerClasses() {
        // Регистрируем в ТОМ ЖЕ ПОРЯДКЕ что и на сервере
        client.getKryo().register(GameState.class);
        client.getKryo().register(PacmanData.class);
        client.getKryo().register(PacmanData.Direction.class);
        client.getKryo().register(Wall.class);
        client.getKryo().register(PlayerInput.class);
        client.getKryo().register(PlayerIdMessage.class);
        client.getKryo().register(ArrayList.class);
        client.getKryo().register(ConcurrentHashMap.class);
        client.getKryo().register(HashMap.class);
        client.getKryo().register(HashSet.class);
        client.getKryo().register(int[].class);
        client.getKryo().register(String.class);
    }

    private void sendInput() {
        if (client == null || !client.isConnected() || playerId == 0) return;

        PlayerInput input = new PlayerInput(playerId);
        input.setUp(Gdx.input.isKeyPressed(Input.Keys.W) || Gdx.input.isKeyPressed(Input.Keys.UP));
        input.setDown(Gdx.input.isKeyPressed(Input.Keys.S) || Gdx.input.isKeyPressed(Input.Keys.DOWN));
        input.setLeft(Gdx.input.isKeyPressed(Input.Keys.A) || Gdx.input.isKeyPressed(Input.Keys.LEFT));
        input.setRight(Gdx.input.isKeyPressed(Input.Keys.D) || Gdx.input.isKeyPressed(Input.Keys.RIGHT));

        client.sendTCP(input);
    }

    @Override
    public void render() {
        stateTime += Gdx.graphics.getDeltaTime();
        sendInput();

        Gdx.gl.glClearColor(0, 0, 0, 1);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);

        camera.update();
        batch.setProjectionMatrix(camera.combined);

        batch.begin();

        if (currentState != null) {
            // Рисуем стены
            for (Wall wall : currentState.getWalls()) {
                float x = wall.getX() * cellSize;
                float y = wall.getY() * cellSize;
                if (wallTexture != null) {
                    batch.draw(wallTexture, x, y, cellSize, cellSize);
                }
            }

            // Рисуем точки
            Set<String> eatenDots = currentState.getEatenDots();
            if (eatenDots == null) {
                eatenDots = new HashSet<>();
            }

            for (int x = 0; x < currentState.getWidth(); x++) {
                for (int y = 0; y < currentState.getHeight(); y++) {
                    if (!isWall(x, y)) {
                        String dotKey = x + "," + y;
                        // Проверяем, не съедена ли точка (из общего состояния)
                        if (!eatenDots.contains(dotKey)) {
                            boolean hasPacman = false;
                            for (PacmanData pacman : currentState.getPacmen().values()) {
                                if ((int) pacman.getX() == x && (int) pacman.getY() == y) {
                                    hasPacman = true;
                                    break;
                                }
                            }
                            if (!hasPacman && dotTexture != null) {
                                float dotX = x * cellSize + (cellSize - dotSize) / 2;
                                float dotY = y * cellSize + (cellSize - dotSize) / 2;
                                batch.draw(dotTexture, dotX, dotY, dotSize, dotSize);
                            }
                        }
                    }
                }
            }

            // Рисуем Пакмана
            for (PacmanData pacman : currentState.getPacmen().values()) {
                TextureRegion frame;

                if (pacman.isMoving()) {
                    Animation<TextureRegion> anim = animations.get(pacman.getDirection());
                    if (anim != null) {
                        frame = anim.getKeyFrame(pacman.getAnimationTime(), true);
                    } else {
                        frame = peaceFrames.get(pacman.getDirection());
                    }
                } else {
                    frame = peaceFrames.get(pacman.getDirection());
                    if (frame == null) {
                        frame = peaceFrames.get(PacmanData.Direction.RIGHT);
                    }
                }

                if (frame == null) {
                    frame = currentFrame;
                }

                float x = pacman.getX() * cellSize;
                float y = pacman.getY() * cellSize;
                batch.draw(frame, x, y, cellSize, cellSize);
            }
        }

        batch.end();
    }

    private boolean isWall(int x, int y) {
        if (currentState == null) return false;
        for (Wall wall : currentState.getWalls()) {
            if (wall.getX() == x && wall.getY() == y) {
                return true;
            }
        }
        return false;
    }

    @Override
    public void dispose() {
        batch.dispose();
        if (gameAtlas != null) gameAtlas.dispose();
        if (client != null) client.stop();
    }
}
