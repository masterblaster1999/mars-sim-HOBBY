package com.mars_sim.libgdx;

import com.badlogic.gdx.Game;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.Screen;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.utils.ScreenUtils;

/**
 * Shared menu screen for both the Drop sample and Mars LibGDX launcher.
 */
public class MainMenuScreen implements Screen {

	private final Game game;
	private final SpriteBatch batch;
	private final BitmapFont font;
	private final boolean marsMode;

	private final OrthographicCamera camera;
	private float elapsed;

	public MainMenuScreen(final MarsProjectLibGDX game) {
		this.game = game;
		this.batch = game.batch;
		this.font = game.font;
		this.marsMode = true;
		this.camera = new OrthographicCamera();
		this.camera.setToOrtho(false, 990, 1000);
	}

	public MainMenuScreen(final DropExtended game) {
		this.game = game;
		this.batch = game.batch;
		this.font = game.font;
		this.marsMode = false;
		this.camera = new OrthographicCamera();
		this.camera.setToOrtho(false, 800, 480);
	}

	@Override
	public void show() {
		elapsed = 0F;
	}

	@Override
	public void render(float delta) {
		elapsed += delta;
		ScreenUtils.clear(0F, 0F, 0.2F, 1F);

		camera.update();
		batch.setProjectionMatrix(camera.combined);
		batch.begin();

		String title = marsMode ? "Mars Simulation Project" : "Drop Sample";
		font.draw(batch, title, 90F, camera.viewportHeight - 80F);

		String subtitle = marsMode ? "LibGDX Launcher" : "Rain Catcher";
		font.draw(batch, subtitle, 90F, camera.viewportHeight - 115F);

		boolean showPrompt = ((int) (elapsed * 2F) % 2) == 0;
		if (showPrompt) {
			font.draw(batch, "Tap or press ENTER to start", 90F, 140F);
		}
		font.draw(batch, "Press ESC to quit", 90F, 105F);

		batch.end();

		if (Gdx.input.isKeyJustPressed(Input.Keys.ESCAPE)) {
			Gdx.app.exit();
			return;
		}

		if (Gdx.input.justTouched()
				|| Gdx.input.isKeyJustPressed(Input.Keys.ENTER)
				|| Gdx.input.isKeyJustPressed(Input.Keys.SPACE)) {
			if (marsMode) {
				game.setScreen(new MarsGameScreen((MarsProjectLibGDX) game));
			}
			else {
				game.setScreen(new GameScreen((DropExtended) game));
			}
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
		// Shared resources belong to Game and are disposed there.
	}
}
