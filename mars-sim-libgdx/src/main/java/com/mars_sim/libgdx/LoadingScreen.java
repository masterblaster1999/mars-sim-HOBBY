package com.mars_sim.libgdx;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.Screen;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.utils.ScreenUtils;

/**
 * Initial splash/loading screen for the LibGDX launcher.
 */
public class LoadingScreen implements Screen {

	private static final float MIN_SECONDS_BEFORE_SKIP = 0.75F;
	private static final float AUTO_ADVANCE_SECONDS = 2.25F;
	private static final String SPLASH_TEXTURE_PATH = "img/marsfamily.jpg";

	private final MarsProjectLibGDX game;
	private final OrthographicCamera camera;

	private Texture splashTexture;
	private float elapsedSeconds;
	private boolean transitioned;

	public LoadingScreen(final MarsProjectLibGDX game) {
		this.game = game;
		this.camera = new OrthographicCamera();
		this.camera.setToOrtho(false, 990, 1000);

		// Optional splash image, fallback to text-only mode if unavailable.
		if (Gdx.files.internal(SPLASH_TEXTURE_PATH).exists()) {
			splashTexture = new Texture(SPLASH_TEXTURE_PATH);
		}
	}

	@Override
	public void show() {
		elapsedSeconds = 0F;
		transitioned = false;
	}

	@Override
	public void render(float delta) {
		elapsedSeconds += delta;
		ScreenUtils.clear(0.02F, 0.02F, 0.06F, 1F);

		camera.update();
		game.batch.setProjectionMatrix(camera.combined);
		game.batch.begin();

		if (splashTexture != null) {
			game.batch.draw(splashTexture, 0F, 0F, camera.viewportWidth, camera.viewportHeight);
		}

		float titleY = camera.viewportHeight - 150F;
		float promptY = 120F;

		game.font.setColor(1F, 1F, 1F, 1F);
		game.font.draw(game.batch, "Mars Simulation Project", 80F, titleY);
		game.font.draw(game.batch, "LibGDX Front-End", 80F, titleY - 35F);

		if (elapsedSeconds >= MIN_SECONDS_BEFORE_SKIP) {
			game.font.draw(game.batch, "Tap or press ENTER to continue", 80F, promptY);
		}
		else {
			game.font.draw(game.batch, "Loading...", 80F, promptY);
		}

		game.batch.end();

		boolean skipRequested = elapsedSeconds >= MIN_SECONDS_BEFORE_SKIP
				&& (Gdx.input.justTouched()
					|| Gdx.input.isKeyJustPressed(Input.Keys.ENTER)
					|| Gdx.input.isKeyJustPressed(Input.Keys.SPACE));
		boolean timedAdvance = elapsedSeconds >= AUTO_ADVANCE_SECONDS;
		if (!transitioned && (skipRequested || timedAdvance)) {
			transitioned = true;
			game.setScreen(new MainMenuScreen(game));
		}
	}

	@Override
	public void resize(int width, int height) {
		camera.setToOrtho(false, width, height);
	}

	@Override
	public void pause() {
		// No-op.
	}

	@Override
	public void resume() {
		// No-op.
	}

	@Override
	public void hide() {
		// No-op.
	}

	@Override
	public void dispose() {
		if (splashTexture != null) {
			splashTexture.dispose();
			splashTexture = null;
		}
	}
}
