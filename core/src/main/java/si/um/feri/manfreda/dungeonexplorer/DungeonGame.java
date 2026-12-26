package si.um.feri.manfreda.dungeonexplorer;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.audio.Sound;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.Sprite;
import com.badlogic.gdx.maps.MapObject;
import com.badlogic.gdx.maps.MapObjects;
import com.badlogic.gdx.maps.objects.RectangleMapObject;
import com.badlogic.gdx.maps.tiled.TiledMap;
import com.badlogic.gdx.maps.tiled.TiledMapTileLayer;
import com.badlogic.gdx.maps.tiled.TmxMapLoader;
import com.badlogic.gdx.maps.tiled.renderers.OrthogonalTiledMapRenderer;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.utils.ScreenUtils;
import com.badlogic.gdx.graphics.g2d.Animation;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.utils.Array;

public class DungeonGame extends ApplicationAdapter {

    private OrthographicCamera camera;

    private TiledMap tiledMap;
    private OrthogonalTiledMapRenderer tiledMapRenderer;

    private TiledMapTileLayer backgroundLayer;
    private TiledMapTileLayer obstaclesLayer;
    private TiledMapTileLayer collectiblesLayer;

    private Animation<TextureRegion> idleAnimation;
    private Animation<TextureRegion> runAnimation;

    private Array<Texture> playerTextures = new Array<>();

    private MapObjects magicObjects;

    private float stateTime = 0f;
    private boolean moving = false;
    private boolean facingRight = true;

    private float tileWidth;
    private float tileHeight;
    private float mapWidthInPx;
    private float mapHeightInPx;

    private Sound collectSound;
    private Sound damageSound;

    private BitmapFont font;
    private GlyphLayout glyphLayout;

    private MapObjects damageObjects;
    private int health;
    private float damageCooldown;

    private Texture knightTexture;
    private Sprite player;

    private int score;

    private float playerSpeed = 60f;

    @Override
    public void create() {

        tiledMap = new TmxMapLoader().load("maps/dungeon.tmx");

        tiledMapRenderer = new OrthogonalTiledMapRenderer(tiledMap);

        magicObjects = tiledMap.getLayers().get("MagicZone").getObjects();

        backgroundLayer = (TiledMapTileLayer)
            tiledMap.getLayers().get("Background");

        obstaclesLayer = (TiledMapTileLayer)
            tiledMap.getLayers().get("Obstacles");

        collectiblesLayer = (TiledMapTileLayer)
            tiledMap.getLayers().get("Collectibles");

        damageObjects = tiledMap.getLayers().get("Damage").getObjects();

        tileWidth = backgroundLayer.getTileWidth();
        tileHeight = backgroundLayer.getTileHeight();

        mapWidthInPx = backgroundLayer.getWidth() * tileWidth;
        mapHeightInPx = backgroundLayer.getHeight() * tileHeight;

        camera = new OrthographicCamera();
        camera.setToOrtho(false, mapWidthInPx, mapHeightInPx);
        camera.update();

        idleAnimation = loadAnimation("idle", 0.2f);
        runAnimation = loadAnimation("run", 0.1f);

        player = new Sprite(idleAnimation.getKeyFrame(0));
        player.setSize(16, 16);
        player.setPosition(32, 32);

        score = 0;
        health = 100;
        damageCooldown = 0f;

        font = new BitmapFont();
        font.getData().setScale(0.7f);

        glyphLayout = new GlyphLayout();

        collectSound = Gdx.audio.newSound(
            Gdx.files.internal("sounds/collect.wav")
        );

        damageSound = Gdx.audio.newSound(
            Gdx.files.internal("sounds/damage.wav")
        );
    }

    private void checkMagicZone() {

        Rectangle playerBounds = new Rectangle(
            player.getX() + 4f,
            player.getY() + 2f,
            8f,
            10f
        );

        for (MapObject object : magicObjects) {

            if (object instanceof RectangleMapObject) {

                Rectangle magicBounds =
                    ((RectangleMapObject) object).getRectangle();

                if (playerBounds.overlaps(magicBounds)) {
                    player.setColor(Color.GREEN);
                    playerSpeed = 30f;
                    return;
                }
            }
        }

        player.setColor(Color.WHITE);
        playerSpeed = 60f;
    }

    private Animation<TextureRegion> loadAnimation(String type, float frameDuration) {

        Array<TextureRegion> frames = new Array<>();

        for (int i = 0; i < 4; i++) {

            Texture texture = new Texture(
                "player/knight_m_" + type + "_anim_f" + i + ".png"
            );

            playerTextures.add(texture);
            frames.add(new TextureRegion(texture));
        }

        return new Animation<>(
            frameDuration,
            frames,
            Animation.PlayMode.LOOP
        );
    }

    private void updateAnimation() {

        stateTime += Gdx.graphics.getDeltaTime();

        TextureRegion currentFrame;

        if (moving) {
            currentFrame = runAnimation.getKeyFrame(stateTime);
        } else {
            currentFrame = idleAnimation.getKeyFrame(stateTime);
        }

        player.setRegion(currentFrame);
        player.setFlip(!facingRight, false);
    }

    private void drawHUD() {
        font.setColor(Color.WHITE);

        font.draw(tiledMapRenderer.getBatch(),
            "Health: " + health, 5, mapHeightInPx - 5);

        font.draw(tiledMapRenderer.getBatch(),
            "Score: " + score, 240, mapHeightInPx - 5);

        if (health <= 0) {

            font.setColor(Color.RED);
            font.getData().setScale(1.5f);

            glyphLayout.setText(font, "GAME OVER");

            font.draw(
                tiledMapRenderer.getBatch(),
                glyphLayout,
                (mapWidthInPx - glyphLayout.width) / 2,
                (mapHeightInPx + glyphLayout.height) / 2
            );

            font.getData().setScale(0.7f);
            font.setColor(Color.WHITE);

            glyphLayout.setText(font, "Press R to restart");

            font.draw(
                tiledMapRenderer.getBatch(),
                glyphLayout,
                (mapWidthInPx - glyphLayout.width) / 2,
                mapHeightInPx / 2 - 20
            );
        }
    }

    private void checkDamage() {

        damageCooldown -= Gdx.graphics.getDeltaTime();

        if (damageCooldown > 0) {
            return;
        }

        Rectangle playerBounds = new Rectangle(
            player.getX() + 4f,
            player.getY() + 2f,
            8f,
            10f
        );

        for (MapObject object : damageObjects) {

            if (object instanceof RectangleMapObject) {

                Rectangle damageBounds =
                    ((RectangleMapObject) object).getRectangle();

                if (playerBounds.overlaps(damageBounds)) {

                    health = Math.max(0, health - 10);

                    damageSound.play(0.5f);

                    damageCooldown = 1f;

                    break;
                }
            }
        }
    }

    private void collectItems() {

        int tileX = (int) (
            (player.getX() + player.getWidth() / 2) / tileWidth
        );

        int tileY = (int) (
            (player.getY() + player.getHeight() / 2) / tileHeight
        );

        if (collectiblesLayer.getCell(tileX, tileY) != null) {

            collectiblesLayer.setCell(tileX, tileY, null);

            score += 10;

            collectSound.play(0.5f);
        }
    }

    private void handleGameplayInput() {
        float distance = playerSpeed * Gdx.graphics.getDeltaTime();

        float oldX = player.getX();
        float oldY = player.getY();

        float newX = oldX;
        float newY = oldY;

        if (Gdx.input.isKeyPressed(Input.Keys.A)) {
            newX -= distance;
            facingRight = false;
        }

        if (Gdx.input.isKeyPressed(Input.Keys.D)) {
            newX += distance;
            facingRight = true;
        }

        if (Gdx.input.isKeyPressed(Input.Keys.W)) {
            newY += distance;
        }

        if (Gdx.input.isKeyPressed(Input.Keys.S)) {
            newY -= distance;
        }

        if (!isBlocked(newX, player.getY())) {
            player.setX(newX);
        }

        if (!isBlocked(player.getX(), newY)) {
            player.setY(newY);
        }

        moving = player.getX() != oldX || player.getY() != oldY;
    }

    private boolean isBlocked(float x, float y) {

        float hitboxX = x + 4f;
        float hitboxY = y + 2f;
        float hitboxWidth = 8f;
        float hitboxHeight = 10f;

        if (hitboxX < 0 || hitboxY < 0 ||
            hitboxX + hitboxWidth > mapWidthInPx ||
            hitboxY + hitboxHeight > mapHeightInPx) {

            return true;
        }

        int left = (int) (hitboxX / tileWidth);

        int right = (int) (
            (hitboxX + hitboxWidth - 0.01f) / tileWidth
        );

        int bottom = (int) (hitboxY / tileHeight);

        int top = (int) (
            (hitboxY + hitboxHeight - 0.01f) / tileHeight
        );

        for (int tileX = left; tileX <= right; tileX++) {

            for (int tileY = bottom; tileY <= top; tileY++) {

                if (obstaclesLayer.getCell(tileX, tileY) != null) {
                    return true;
                }
            }
        }

        return false;
    }

    private void restartGame() {

        tiledMap.dispose();
        tiledMap = new TmxMapLoader().load("maps/dungeon.tmx");

        tiledMapRenderer.setMap(tiledMap);

        backgroundLayer = (TiledMapTileLayer)
            tiledMap.getLayers().get("Background");

        obstaclesLayer = (TiledMapTileLayer)
            tiledMap.getLayers().get("Obstacles");

        collectiblesLayer = (TiledMapTileLayer)
            tiledMap.getLayers().get("Collectibles");

        magicObjects = tiledMap.getLayers().get("MagicZone").getObjects();

        playerSpeed = 60f;
        player.setColor(Color.WHITE);

        damageObjects = tiledMap.getLayers().get("Damage").getObjects();

        health = 100;
        score = 0;
        damageCooldown = 0f;

        player.setPosition(32, 32);

        stateTime = 0f;
        moving = false;
        facingRight = true;

        player.setRegion(idleAnimation.getKeyFrame(0));
        player.setFlip(false, false);
    }

    @Override
    public void render() {
        ScreenUtils.clear(0f, 0f, 0f, 1f);

        if (health > 0) {
            handleGameplayInput();
            collectItems();
            checkDamage();
            checkMagicZone();
            updateAnimation();
        } else {
            if (Gdx.input.isKeyJustPressed(Input.Keys.R)) {
                restartGame();
            }
        }

        camera.update();

        tiledMapRenderer.setView(camera);
        tiledMapRenderer.render();

        tiledMapRenderer.getBatch().begin();

        player.draw(tiledMapRenderer.getBatch());
        drawHUD();

        tiledMapRenderer.getBatch().end();
    }

    @Override
    public void dispose() {
        font.dispose();

        collectSound.dispose();
        damageSound.dispose();

        tiledMapRenderer.dispose();
        tiledMap.dispose();

        for (Texture texture : playerTextures) {
            texture.dispose();
        }
    }
}
