package com.mars_sim.libgdx;

import java.util.concurrent.atomic.AtomicBoolean;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.Screen;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.utils.ScreenUtils;
import com.mars_sim.headless.MarsProjectHeadlessStarter;

/**
 * Screen that launches the headless simulation process from the LibGDX shell.
 */
public class MarsGameScreen implements Screen {

	private static final AtomicBoolean HEADLESS_START_REQUESTED = new AtomicBoolean(false);

	private final MarsProjectLibGDX game;
	private final OrthographicCamera camera;

	private volatile String statusText = "Preparing simulation startup...";
	private volatile String detailText = "";
	private Thread launchThread;

	public MarsGameScreen(final MarsProjectLibGDX game) {
		this.game = game;
		this.camera = new OrthographicCamera();
		this.camera.setToOrtho(false, 990, 1000);
	}

	@Override
	public void show() {
		if (!HEADLESS_START_REQUESTED.compareAndSet(false, true)) {
			statusText = "Headless simulation is already running or has been started.";
			detailText = "Press ESC to return to menu.";
			return;
		}

		statusText = "Launching headless simulation process...";
		detailText = "This can take several seconds.";
		launchThread = new Thread(this::launchHeadless, "mars-sim-headless-launch");
		launchThread.setDaemon(true);
		launchThread.start();
	}

	private void launchHeadless() {
		try {
			MarsProjectHeadlessStarter.main(new String[] {"-new"});
			statusText = "Headless simulation process finished.";
			detailText = "Press ESC to return to menu.";
		}
		catch (RuntimeException ex) {
			HEADLESS_START_REQUESTED.set(false);
			statusText = "Failed to launch headless simulation.";
			detailText = ex.getMessage() != null ? ex.getMessage() : ex.getClass().getSimpleName();
		}
	}

	@Override
	public void render(float delta) {
		ScreenUtils.clear(0.07F, 0.03F, 0.03F, 1F);

		camera.update();
		game.batch.setProjectionMatrix(camera.combined);

		game.batch.begin();
		game.font.draw(game.batch, "Mars Simulation Runtime", 80F, camera.viewportHeight - 90F);
		game.font.draw(game.batch, statusText, 80F, camera.viewportHeight - 140F);
		if (!detailText.isEmpty()) {
			game.font.draw(game.batch, detailText, 80F, camera.viewportHeight - 175F);
		}
		game.font.draw(game.batch, "Press ESC to return to main menu.", 80F, 110F);
		game.batch.end();

		if (Gdx.input.isKeyJustPressed(Input.Keys.ESCAPE)) {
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
		// No-op.
	}
}
