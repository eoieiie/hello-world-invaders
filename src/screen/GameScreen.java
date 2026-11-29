package screen;


import java.awt.Color;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.LinkedList;
import java.util.Queue;
import java.util.Random;
import java.util.Set;

import engine.soundEngine.Sound;
import engine.soundEngine.SoundManager;
import engine.CoinDropManager;
import engine.Cooldown;
import engine.Core;
import engine.DrawManager;
import engine.CurrencyManager;
import engine.GameSettings;
import engine.GameState;
import engine.Achievement;
import engine.DamageDimEffect;
import engine.LightningChain;
import engine.GameEvents;
import engine.GlitchEffect;
import engine.HudFeedback;
import engine.PurchaseManager;
import engine.MeteorManager;
import engine.RespawnBlink;
import engine.ScreenShake;
import engine.PointsEffect;
import engine.PlayerSounds;
import engine.soundEngine.ItemSounds;
import entity.Bullet;
import entity.BulletPool;
import entity.Coin;
import entity.CoinPool;
import entity.EnemyShip;
import entity.Boss;
import entity.MidBoss;
import entity.FinalBoss;
import entity.EnemyShipFormation;
import entity.Entity;
import entity.Particle;
import entity.Ship;
import item.ItemSystem;
import item.ItemAPI.EventType;
import item.ItemAPI.ItemEvent;

/**
 * Implements the game screen, where the action happens.
 *
 * @author <a href="mailto:RobertoIA1987@gmail.com">Roberto Izquierdo Amo</a>
 *
 */
public class GameScreen extends Screen {

	/** Entry animation uses the slow motion duration from Screen Rules. */
	private static final int ENTRY_WARP_MS = 600;
	/** Keep the stage label visible for another 600 ms after the warp. */
	private static final int STAGE_INTRO_MS = ENTRY_WARP_MS + 600;
	/** Bonus score for each life remaining at the end of the level. */
	private static final int LIFE_SCORE = 100;
	/** Minimum time between bonus ship's appearances. */
	private static final int BONUS_SHIP_INTERVAL = 20000;
	/** Maximum variance in the time between bonus ship's appearances. */
	private static final int BONUS_SHIP_VARIANCE = 10000;
	/** Time until bonus ship explosion disappears. */
	private static final int BONUS_SHIP_EXPLOSION = 500;
	/** Time from finishing the level to screen change. */
	private static final int SCREEN_CHANGE_INTERVAL = 1500;
	// Game over animation timings. AUTHORED BY: VFX TEAM (Effection)
	/** Pause after the player ship explodes, before enemies disappear. */
	private static final int GAME_OVER_PAUSE = 500;
	/** Time between the first enemy rows starting to shrink on game over. */
	private static final int GAME_OVER_ROW_INTERVAL_START = 400;
	/** Fastest time between enemy rows starting to shrink on game over. */
	private static final int GAME_OVER_ROW_INTERVAL_MIN = 250;
	/** Reduction of the row interval after each enemy row starts. */
	private static final int GAME_OVER_ROW_INTERVAL_STEP = 50;
	/** Time an enemy takes to shrink and fade out on game over. */
	private static final int GAME_OVER_SHRINK_DURATION = 450;
	/** Time after the last enemy disappears before the banner appears. */
	private static final int GAME_OVER_LAST_ROW_HOLD = 400;
	/** Text of the game over banner. */
	private static final String GAME_OVER_TEXT = "GAME OVER";
	/** Time between each letter of the game over banner appearing. */
	private static final int GAME_OVER_TYPE_INTERVAL = 100;
	/** Time the game over banner stays on or off while blinking. */
	private static final int GAME_OVER_BLINK_INTERVAL = 200;
	/** Number of times the game over banner blinks. */
	private static final int GAME_OVER_BLINK_COUNT = 3;
	/** Time the game over banner stays steady before fading out. */
	private static final int GAME_OVER_TEXT_HOLD = 600;
	/** Time the fade to black takes before the game over menu. */
	private static final int GAME_OVER_FADE_DURATION = 800;
	/** How long an achievement unlock popup remains visible. */
	private static final int ACHIEVEMENT_POPUP_INTERVAL = 3000;
	/** Time used for the popup to slide in. */
	private static final int ACHIEVEMENT_POPUP_SLIDE_IN = 250;
	/** Time used for the popup to slide out. */
	private static final int ACHIEVEMENT_POPUP_SLIDE_OUT = 350;
	/** Height of the interface separation line. */
	private static final int SEPARATION_LINE_HEIGHT = 40;
	/**
	 * How far the ship can move up from its starting row. The enemy
	 * formation stops 60 px above the bottom of the screen at the lowest,
	 * and the ship starts 30 px above it, so 30 px keeps the two apart.
	 */
	private static final int SHIP_BAND_HEIGHT = 30;
	/** Lives at or below this value start the glitch. */
	private static final int LOW_HEALTH_LIVES = 1;
	/** Low-life effect duration (ms). */
	private static final int LOW_HEALTH_EFFECT_DURATION = 5000;
	/** Coins awarded when a regular enemy's drop chance succeeds. */
	private static final int COIN_VALUE = 1;
	/** Coins guaranteed when the special bonus ship is destroyed. */
	private static final int BONUS_COIN_VALUE = 5;
	/** Delay before the extra score boost popup follows the normal one (ms, Team CS). */
	private static final int SCORE_BOOST_POPUP_DELAY = 250;
	/** The extra score boost popup starts this much lower, so the two can be told apart (px, Team CS). */
	private static final int SCORE_BOOST_POPUP_OFFSET_Y = 14;
	/** Minimum time between two pause-key toggles, to debounce the key. */
	private static final int PAUSE_KEY_DEBOUNCE = 200;
	/** Minimum time between two pause-menu cursor moves. */
	private static final int PAUSE_SELECTION_DEBOUNCE = 200;
	/** Whether the game is in practice mode. */
	private final boolean practiceMode;

	/**
	 * Options listed in the pause menu, in the order they are drawn.
	 */
	private enum PauseOption {
		/** Closes the pause menu and continues the level. */
		RESUME("Resume"),
		/** Restarts the current level from the beginning. */
		RESTART("Restart"),
		/** Ends the run and returns to the score / main menu flow. */
		QUIT("Quit to menu");

		/** Text drawn for this option. */
		private final String label;

		PauseOption(final String label) {
			this.label = label;
		}

		/**
		 * @return Text drawn for this option.
		 */
		private String getLabel() {
			return this.label;
		}

		/**
		 * @return Option below this one, wrapping around to the top.
		 */
		private PauseOption next() {
			PauseOption[] values = values();
			return values[(this.ordinal() + 1) % values.length];
		}

		/**
		 * @return Option above this one, wrapping around to the bottom.
		 */
		private PauseOption previous() {
			PauseOption[] values = values();
			return values[(this.ordinal() - 1 + values.length) % values.length];
		}
	}

	/** Current game difficulty settings. */
	private GameSettings gameSettings;
	/** Current difficulty level number. */
	private int level;
	/** Formation of enemy ships. */
	private EnemyShipFormation enemyShipFormation;
	/** Player's ship. */
	private Ship ship;
	/** Warp In effect, null if not bought. AUTHORED BY: VFX TEAM (Effection) */
	private engine.WarpIn warpIn;
	/** Bonus enemy ship that appears sometimes. */
	private EnemyShip enemyShipSpecial;
	/** Minimum time between bonus ship appearances. */
	private Cooldown enemyShipSpecialCooldown;
	/** Time until bonus ship explosion disappears. */
	private Cooldown enemyShipSpecialExplosionCooldown;
	/** Time from finishing the level to screen change. */
	private Cooldown screenFinishedCooldown;

	// Game over animation state. AUTHORED BY: VFX TEAM (Effection)
	/** Time until the next enemy row explodes on game over. */
	private Cooldown gameOverRowCooldown;
	/** Current time between enemy rows starting to shrink on game over. */
	private int gameOverRowInterval;
	/** Enemies shrinking on game over, with the moment each one started. */
	private Map<EnemyShip, Long> shrinkingEnemies;
	/** Moment the last enemy disappeared, 0 while enemies remain. */
	private long gameOverLastEnemyGone;
	/** Moment the game over banner starts appearing. */
	private long gameOverBannerStart;
	/** Checks if the game over sequence is playing. */
	private boolean gameOverActive;
	/** Checks if the game over banner is shown. */
	private boolean showGameOverText;

	/** Time until the achievement unlock popup closes. */
	private Cooldown achievementPopupCooldown;
	/** Achievement currently shown in the unlock popup. */
	private Achievement unlockedAchievement;
	/** Achievements waiting to be shown in the unlock popup. */
	private Queue<Achievement> achievementPopupQueue;
	/** Time when the current achievement popup started. */
	private long achievementPopupStartedAt;
	/** Set of all bullets fired by on screen ships. */
	private Set<Bullet> bullets;
	/** Set of coins currently dropped and falling on screen. */
	private Set<Coin> coins;
	/** Coins picked up since this level (or its last restart) began. They
	 * are already banked in CurrencyManager, so a restart has to take them
	 * back, or restarting would be a free coin farm. */
	private int coinsCollectedThisLevel;
	/** Decides, with a low configurable chance, whether a kill drops a
	 * coin, so currency income doesn't scale 1:1 with kills. */
	private CoinDropManager coinDropManager;
	/** Current score. */
	private int score;
	/** Player lives left. */
	private int lives;
	/** Timing and previous values for score and life HUD responses. */
	private final HudFeedback hudFeedback = new HudFeedback();
	/** Total bullets shot by the player. */
	private int bulletsShot;
	/** Total ships destroyed by the player. */
	private int shipsDestroyed;
    /** Total coins collected by the player. */
    private int coinsCollected;
	/** Moment the game starts. */
	private long gameStartTime;
	/** Checks if the level is finished. */
	private boolean levelFinished;
	/** Sparkles from destroyed ships. AUTHORED BY: VFX TEAM (Effection) */
	private List<Particle> particles = new ArrayList<Particle>();
	/** Debris pieces thrown when the player ship explodes. */
	private static final int SHIP_DEBRIS = 10;
	/** Debris pieces thrown when a boss explodes. */
	private static final int BOSS_DEBRIS = 18;
	/** Random source for debris directions. */
	private final Random debrisRandom = new Random();
	/** Time the player ship was last hit, for its recovery blink. */
	private long shipHitAt;
	/** Colors the sparkles can have. AUTHORED BY: VFX TEAM (Effection) */
	private static final Color[] SPARKLE_COLORS = { Color.WHITE,
			Color.YELLOW, Color.ORANGE, Color.CYAN };
	/** Checks if a bonus life is received. */
	private boolean bonusLife;
	/** Timer for the low-life effect. */
	private Cooldown lowHealthTimer;
	/** Lives in the last frame. */
	private int prevLives;
	/** True while the low-life effect is on. */
	private boolean lowHealthActive;

	/** Whether the player has taken actual damage during this run. */
	private boolean tookDamage;
	/** Dims the screen when the player is hit. */
	private DamageDimEffect damageDim;
	/** Lightning Chain kill effect. AUTHORED BY: VFX TEAM (Effection) */
	private LightningChain lightningChain;
	/** Test switch: java -Dvfx.lightning=true turns it on without buying. */
	private static final boolean LIGHTNING_ON = Boolean.getBoolean("vfx.lightning");
	/** True when Lightning Chain is bought and switched on (or the test switch is on). */
	private boolean lightningOn;
	/** Glitch effect for low health. */
	private GlitchEffect glitch;
	/** Screen shake when an enemy is destroyed. */
	private ScreenShake screenShake;
	/** True if Comet Trail is bought and switched on. AUTHORED BY: VFX TEAM (Effection) */
	private boolean cometTrailOn;
	/** Bonus meteor and its diamonds. AUTHORED BY: VFX TEAM (Effection) */
	private MeteorManager meteors;
	/** Points shown when enemies are destroyed. AUTHORED BY: VFX TEAM (Effection) */
	private PointsEffect pointsEffect;
	/** Ghost Trail ship effect, null if not bought or switched off. AUTHORED BY: VFX TEAM (Effection) */
	private engine.GhostTrail ghostTrail;
	/** Diamonds earned this run but not yet cashed out; lost on death,
	 * banked into DiamondManager only when the player cashes out. */
	private int pendingDiamonds;
	/** Levels cleared alive during the current run. */
	private int levelsCompletedRun;
	/** Score boost popups waiting to be shown (Team CS): {due time, x, y, points, bonus ship 1/0}. */
	private List<long[]> scoreBoostPopups;
	/** Item system of this run (Team CS). Kept across levels by ItemSystem. */
	private ItemSystem items;
	/** Item slot keys (1-9) held last frame, so holding a key uses it once. */
	private boolean[] itemSlotKeysHeld = new boolean[9];
	/** Skin chosen in Customize; animated skins change colour each frame (GoG). */
	private shop.Skin skin;
	/** Whether gameplay is currently paused. */
	private boolean paused;
	/** Wall-clock time when the current pause began. */
	private long pauseStartedAt;
	/** Whether the player chose Quit to menu from the pause menu. */
	private boolean quitToMenu;
	/** Debounces the pause key so holding it doesn't toggle every frame. */
	private Cooldown pauseKeyCooldown;
	/** Debounces cursor moves in the pause menu. */
	private Cooldown pauseSelectionCooldown;
	/** Ignores a Space held from gameplay until it is released (HW-66). */
	private final KeyReleaseGate pauseConfirmGate = new KeyReleaseGate();
	private final KeyReleaseGate gameOverSkipGate = new KeyReleaseGate();
	/** Option the cursor is on in the pause menu. */
	private PauseOption pauseSelection;
	/** Score the level started with, restored by "Restart". */
	private final int initialScore;
	/** Lives the level started with (bonus life included), restored by
	 * "Restart". */
	private final int initialLives;
	/** Bullets-shot count the level started with, restored by "Restart". */
	private final int initialBulletsShot;
	/** Ships-destroyed count the level started with, restored by
	 * "Restart". */
	private final int initialShipsDestroyed;
	/** Pending diamonds the level started with, restored by "Restart". */
	private final int initialPendingDiamonds;
	/** Number of diamonds to clear in boss practice mode. */
	private static final int BOSS_PRACTICE_LEVEL_5_DIAMONDS = 3;
	private static final int BOSS_PRACTICE_LEVEL_10_DIAMONDS = 5;

	/** Boss encounter; normal stages use enemyShipFormation instead. */
	private Boss midBoss;

	/** Creates a normal-play screen with practice mode disabled. */
	public GameScreen(final GameState gameState,
			final GameSettings gameSettings, final boolean bonusLife,
			final int width, final int height, final int fps) {
		this(gameState, gameSettings, bonusLife,
			width, height, fps, false);
	}

	/**
	 * Constructor, establishes the properties of the screen.
	 *
	 * @param gameState
	 *            Current game state.
	 * @param gameSettings
	 *            Current game settings.
	 * @param bonusLife
	 *            Checks if a bonus life is awarded this level.
	 * @param width
	 *            Screen width.
	 * @param height
	 *            Screen height.
	 * @param fps
	 *            Frames per second, frame rate at which the game is run.
	 * @param practiceMode
	 *			  Whether this screen runs a standalone boss challenge.
	 */
	public GameScreen(final GameState gameState,
					final GameSettings gameSettings, final boolean bonusLife,
					final int width, final int height, final int fps, final boolean practiceMode) {
		super(width, height, fps);

		this.gameSettings = gameSettings;
		this.bonusLife = bonusLife;
		this.level = gameState.getLevel();
		this.score = gameState.getScore();
		this.lives = gameState.getLivesRemaining();
		if (this.bonusLife)
			this.lives++;
		this.bulletsShot = gameState.getBulletsShot();
		this.shipsDestroyed = gameState.getShipsDestroyed();
		this.pendingDiamonds = gameState.getPendingDiamonds();
		this.levelsCompletedRun = gameState.getLevelsCompletedRun();
        this.coinsCollected = gameState.getCoinsCollected();
		this.tookDamage = false;
		this.practiceMode = practiceMode;


		// Snapshot of how the level started, so "Restart" has something to
		// come back to.
		this.initialScore = this.score;
		this.initialLives = this.lives;
		this.initialBulletsShot = this.bulletsShot;
		this.initialShipsDestroyed = this.shipsDestroyed;
		this.initialPendingDiamonds = this.pendingDiamonds;
	}

	/**
	 * Initializes basic screen properties, and adds necessary elements.
	 */
	public final void initialize() {
		super.initialize();
		SoundManager.getInstance().playBgm(Sound.BGM_GAME);

		// Initialize the player in both boss and normal stages.
		this.ship = new Ship(this.width / 2, this.height - 30,
				Core.getSelectedShipType());
		this.ship.setVerticalBand(
				this.ship.getPositionY() - SHIP_BAND_HEIGHT,
				this.ship.getPositionY());

		// Distinct mid-boss and final boss encounters.
		if (this.level == 5 || this.level == 10) {
			this.midBoss = this.level == 5
					? new MidBoss(this.width / 2 - 16, 60, DrawManager.SpriteType.MidBoss1)
					: new FinalBoss(this.width / 2 - 24, 60, DrawManager.SpriteType.FinalBoss1);
		} else {
			this.enemyShipFormation = new EnemyShipFormation(this.gameSettings, this.level);
			this.enemyShipFormation.attach(this);
		}
		// Skin chosen in Customize (GoG - Currency System).
		this.skin = PurchaseManager.getInstance().getSelectedSkin();
		this.ship.setSkinColor(this.skin.getColor());
		// Ship look chosen in Customize (A1): only the sprite changes.
		shop.ShapeSkin shape = PurchaseManager.getInstance()
				.getSelectedShape(this.ship.getType());
		this.ship.setShapeSprite(shape == null ? null : shape.getSprite());
		// Appears each 10-30 seconds.
		this.enemyShipSpecialCooldown = Core.getVariableCooldown(
				BONUS_SHIP_INTERVAL, BONUS_SHIP_VARIANCE);
		this.enemyShipSpecialCooldown.reset();
		this.enemyShipSpecialExplosionCooldown = Core
				.getCooldown(BONUS_SHIP_EXPLOSION);
		this.screenFinishedCooldown = Core.getCooldown(SCREEN_CHANGE_INTERVAL);
		this.lowHealthTimer = Core.getCooldown(LOW_HEALTH_EFFECT_DURATION);
		this.prevLives = this.lives;
		this.hudFeedback.reset(this.score, this.lives);
		this.lowHealthActive = false;
		this.bullets = new HashSet<Bullet>();
		this.cometTrailOn = PurchaseManager.getInstance().isEffectOn("comet_trail"); // AUTHORED BY: VFX TEAM (Effection)
		this.damageDim = new DamageDimEffect(900, 0.75f,
				new java.awt.Color(150, 0, 0));  //new update dim effect
		GameEvents.subscribe(GameEvents.Type.PLAYER_HIT, this.damageDim);
		this.lightningChain = new LightningChain(); // AUTHORED BY: VFX TEAM (Effection)
		this.lightningOn = LIGHTNING_ON || PurchaseManager.getInstance().isEffectOn("lightning_chain");   // Lightning Chain, on unless switched off in Customize.
		GameEvents.subscribe(GameEvents.Type.PLAYER_HIT, this.lightningChain);
		this.glitch = new GlitchEffect();
		this.screenShake = new ScreenShake();
		this.meteors = new MeteorManager(this.level, this.width, this.height,SEPARATION_LINE_HEIGHT);
		this.pointsEffect = new PointsEffect(SEPARATION_LINE_HEIGHT);
		this.scoreBoostPopups = new ArrayList<long[]>(); // Item System (Team CS)
		// Warp In effect, null if not bought or switched off. AUTHORED BY: VFX TEAM (Effection) */
		if (PurchaseManager.getInstance().isEffectOn("warp_in")) {
			this.warpIn = new engine.WarpIn();
		}
		if (PurchaseManager.getInstance().isEffectOn("ghost_trail"))		// Ghost Trail, on unless switched off in Customize. AUTHORED BY: VFX TEAM (Effection)
			this.ghostTrail = new engine.GhostTrail();
		this.coins = new HashSet<Coin>();
		this.coinsCollectedThisLevel = 0;
		this.achievementPopupQueue = new LinkedList<Achievement>();
		this.coinDropManager = new CoinDropManager();
		this.pauseKeyCooldown = Core.getCooldown(PAUSE_KEY_DEBOUNCE);
		this.pauseSelectionCooldown = Core.getCooldown(PAUSE_SELECTION_DEBOUNCE);
		this.pauseSelection = PauseOption.RESUME;
		this.pauseStartedAt = 0;

		// Item System (Team CS): initialize item state for the selected mode.
		if (this.practiceMode) {
			// Boss challenge: fresh item state with the currently equipped item.
			this.items = ItemSystem.newPracticeRun();
		} else {
			// Normal gameplay: maintains item state between stages.
			this.items = ItemSystem.forLevel(this.level);
		}
		this.items.beginLevel(this.level, this.width, this.ship,
				new ItemSystem.GameHooks() {
					public int getLives() { return lives; }
					public void addLife() { lives++; }
					public void addScore(final int points) { score += points; }
				});

		// Start the stage banner and optional warp together.
		this.gameStartTime = System.currentTimeMillis();
		if (this.warpIn != null) {
			this.warpIn.startLevel(ENTRY_WARP_MS);
		}
	}

	static boolean stageIntroActive(final long elapsedMillis) {
		return elapsedMillis < STAGE_INTRO_MS;
	}

	private boolean stageIntroActive() {
		return stageIntroActive(System.currentTimeMillis() - this.gameStartTime);
	}

	/**
	 * Starts the 5 s low-life effect when lives become 1. Stops on timeout
	 * or life gain.
	 * AUTHORED BY: VFX TEAM (Effection)
	 */
	private void updateLowHealthEffect() {
		boolean lowHealth = this.lives > 0 && this.lives <= LOW_HEALTH_LIVES;
		if (lowHealth && this.lives != this.prevLives)
			this.lowHealthTimer.reset();
		this.prevLives = this.lives;
		this.lowHealthActive = lowHealth && !this.lowHealthTimer.checkFinished();
	}

	/**
	 * Starts the action.
	 *
	 * @return Next screen code.
	 */
	public final int run() {
		try {
			super.run();
		} finally {
			GameEvents.unsubscribe(GameEvents.Type.PLAYER_HIT, this.damageDim);
			GameEvents.unsubscribe(GameEvents.Type.PLAYER_HIT, this.lightningChain);
		}

		this.items.endLevel(); // Item System (Team CS)


		this.score += lifeBonus(this.lives);
		this.logger.info("Screen cleared with a score of " + this.score);

		return this.returnCode;
	}

	/**
	 * Bonus added when the screen ends: LIFE_SCORE for every life left after
	 * the first. A run that ended with no lives left gets no bonus, instead
	 * of losing points.
	 *
	 * @param lives
	 *            Lives left when the screen ends.
	 * @return Points to add, never negative.
	 */
	static int lifeBonus(final int lives) {
		return LIFE_SCORE * Math.max(0, lives - 1);
	}

	/**
	 * Updates the elements on screen and checks for events.
	 */
	protected final void update() {
		super.update();
		applyShipBonuses();
		handlePauseKey();

		if (this.paused) {
			updatePauseMenu();
			draw();
			return;
		}

		if (!stageIntroActive() && !this.levelFinished)
			updateGameplay();
		updateWorld();
		draw();

		if (updateGameOver())
			return;
		finishLevelWhenOver();
		closeScreenWhenDone();
	}

	/**
	 * Applies what changes the ship before anything reads it this frame.
	 */
	private void applyShipBonuses() {
		// Item System (Team CS): item bonuses on top of the base fire rate,
		// bullet speed and movement speed (stacks and the boost item).
		this.ship.setItemBonuses(
				this.items.fireRateBonus(this.ship.getBaseFireRate()),
				this.items.bulletSpeedBonus(),
				this.items.movementSpeedBonus(this.ship.getBaseSpeed()));
		// Animated skins (GoG); plain skins return the same colour.
		this.ship.setSkinColor(this.skin.colorAt(System.currentTimeMillis()));
	}

	/**
	 * Pauses or resumes when P is pressed. Holding P toggles once.
	 */
	private void handlePauseKey() {
		if (!inputManager.isKeyDown(KeyEvent.VK_P)
				|| !this.pauseKeyCooldown.checkFinished())
			return;

		if (this.paused)
			resumeGameplay();
		else
			pauseGameplay();
		this.pauseKeyCooldown.reset();
		// Ghost Trail starts fresh after a pause. AUTHORED BY: VFX TEAM (Effection)
		if (this.ghostTrail != null)
			this.ghostTrail.clear();
		this.pauseSelection = PauseOption.RESUME;
		this.logger.info(this.paused ? "Game paused" : "Game resumed");
	}

	/** Stops gameplay and opens the pause menu. */
	private void pauseGameplay() {
		this.paused = true;
		this.pauseStartedAt = System.currentTimeMillis();
		// Space held to fire must not confirm "Resume" at once.
		this.pauseConfirmGate.close();
		this.pauseSelectionCooldown.reset();
	}

	/**
	 * One frame of play: the player, the bonus ship and the enemies. Runs
	 * only after the stage intro and before the level is finished.
	 */
	private void updateGameplay() {
		if (!this.ship.isDestroyed())
			handlePlayerInput();

		moveSpecialShip();
		spawnOrRemoveSpecialShip();

		this.ship.update();
		updateEnemies();
		updateLowHealthEffect();
		this.ship.setBlinking(this.lowHealthActive);
	}

	/** Reads the movement, fire and item keys. */
	private void handlePlayerInput() {
		moveShipSideways();
		moveShipInBand();
		if (inputManager.isKeyDown(KeyEvent.VK_SPACE)) {
			// Count bullets, not trigger pulls: Two Way fires two at
			// once, and accuracy is kills per bullet.
			int bulletsBefore = this.bullets.size();
			if (this.ship.shoot(this.bullets))
				this.bulletsShot += this.bullets.size() - bulletsBefore;
		}
		useItemSlots(); // Item System (Team CS)
	}

	/** Left and right, stopping at the screen borders. */
	private void moveShipSideways() {
		boolean moveRight = inputManager.isKeyDown(KeyEvent.VK_RIGHT)
				|| inputManager.isKeyDown(KeyEvent.VK_D);
		boolean moveLeft = inputManager.isKeyDown(KeyEvent.VK_LEFT)
				|| inputManager.isKeyDown(KeyEvent.VK_A);

		boolean isRightBorder = this.ship.getPositionX()
				+ this.ship.getWidth() + this.ship.getSpeed() > this.width - 1;
		boolean isLeftBorder = this.ship.getPositionX()
				- this.ship.getSpeed() < 1;

		if (moveRight && !isRightBorder) {
			this.ship.moveRight();
		}
		if (moveLeft && !isLeftBorder) {
			this.ship.moveLeft();
		}
	}

	/** Up and down, only inside the bottom band (HW-105). */
	private void moveShipInBand() {
		boolean moveUp = inputManager.isKeyDown(KeyEvent.VK_UP)
				|| inputManager.isKeyDown(KeyEvent.VK_W);
		boolean moveDown = inputManager.isKeyDown(KeyEvent.VK_DOWN)
				|| inputManager.isKeyDown(KeyEvent.VK_S);
		if (moveUp && !moveDown) {
			this.ship.moveUp();
		} else if (moveDown && !moveUp) {
			this.ship.moveDown();
		}
	}

	/** Moves the bonus ship, or removes it once its explosion is over. */
	private void moveSpecialShip() {
		if (this.enemyShipSpecial == null)
			return;
		if (!this.enemyShipSpecial.isDestroyed())
			this.enemyShipSpecial.move(this.items.enemiesFrozen() ? 0 : 2, 0);
		else if (this.enemyShipSpecialExplosionCooldown.checkFinished())
			this.enemyShipSpecial = null;
	}

	/** Sends in a bonus ship when it is due, and drops one that got away. */
	private void spawnOrRemoveSpecialShip() {
		if (this.enemyShipSpecial == null
				&& this.enemyShipSpecialCooldown.checkFinished()) {
			this.enemyShipSpecial = new EnemyShip();
			this.enemyShipSpecialCooldown.reset();
			this.logger.info("A special ship appears");
		}
		if (this.enemyShipSpecial != null
				&& this.enemyShipSpecial.getPositionX() > this.width) {
			this.enemyShipSpecial = null;
			this.logger.info("The special ship has escaped");
		}
	}

	/** Moves and fires the boss, or the formation on a normal stage. */
	private void updateEnemies() {
		if (this.midBoss != null) {
			if (!this.items.enemiesFrozen()) {
				this.midBoss.update();
				this.midBoss.moveBoss(this.width, this.height, this.gameSettings);
			}
			this.midBoss.setTarget(
					this.ship.getPositionX() + this.ship.getWidth() / 2,
					this.ship.getPositionY() + this.ship.getHeight() / 2);
			this.midBoss.shoot(this.bullets, this.gameSettings);
		} else {
			if (!this.items.enemiesFrozen())
				this.enemyShipFormation.update();
			this.enemyShipFormation.shoot(this.bullets);
			this.meteors.trySpawn(this.enemyShipFormation, this.ship); // VFX meteor needs a normal formation.
		}
	}

	/**
	 * Everything that keeps moving every unpaused frame, the stage intro
	 * and the end of the level included: items, collisions, bullets,
	 * particles, coins, meteors and popups.
	 */
	private void updateWorld() {
		// Item System (Team CS): drops fall/expire, pickups, effect timers.
		this.items.update(this.ship, !stageIntroActive()
				&& !this.levelFinished && this.lives > 0
				&& !this.ship.isDestroyed());
		manageCollisions();
		showScoreBoostPopups(); // Item System (Team CS)
		cleanBullets();
		updateParticles(); // AUTHORED BY: VFX TEAM (Effection)
		this.lightningChain.update();
		updateCoins();
		this.pendingDiamonds += this.meteors.update(this.ship, this.lives > 0); // VFX TEAM (Effection): updates the meteor and its diamonds, returns the diamonds to be added to pending
		handleItemEvents();
		updateAchievementPopup();
	}

	/**
	 * Starts the game over sequence when the player runs out of lives and
	 * keeps it going. AUTHORED BY: VFX TEAM (Effection)
	 *
	 * @return True while the sequence owns the rest of the frame.
	 */
	private boolean updateGameOver() {
		if (this.lives == 0 && !this.levelFinished)
			startGameOverSequence();
		if (!this.gameOverActive)
			return false;

		if (this.gameOverSkipGate.accept(inputManager.isKeyDown(KeyEvent.VK_SPACE))) {
			this.logger.info("Skipping game over animation.");
			this.isRunning = false;
		} else {
			updateGameOverSequence();
		}
		return true;
	}

	/**
	 * Marks the level finished the first frame it is cleared or lost, and
	 * rewards a clear the player survived.
	 */
	private void finishLevelWhenOver() {
		boolean isCleared = this.midBoss != null
				? this.midBoss.isDestroyed() : this.enemyShipFormation.isEmpty();
		if ((isCleared || this.lives == 0)
				&& !this.levelFinished) {
			this.levelFinished = true;
			this.screenFinishedCooldown.reset();

			if (isCleared && this.lives > 0)
				rewardLevelClear();
		}
	}

	/**
	 * Level cleared alive: level N is worth N diamonds, kept pending
	 * until cashed out (see engine.DiamondManager), and coins still
	 * falling are collected so the last kills' drops aren't lost.
	 */
	private void rewardLevelClear() {
		this.levelsCompletedRun++; // Sharpshooter tiers (Mantis)
		SoundManager.getInstance().stopBgm();
		SoundManager.getInstance().playSfx(Sound.VICTORY);
		this.pendingDiamonds += levelClearDiamonds(this.level, this.practiceMode);
		collectRemainingCoins();
		this.items.collectRemainingDrops(); // HW-130: items still falling are collected too
		this.pendingDiamonds += this.meteors.collectRemaining(); // VFX TEAM (Effection): collects remaining diamonds from the meteor and adds them to pending
		showUnlockedAchievement(Core.getAchievementManager().recordRunCoins(this.coinsCollected));
		if (!this.practiceMode)
			recordLevelClearAchievements();
	}

	/**
	 * Diamonds for clearing a level alive. Normal play pays the level
	 * number. Boss practice pays a fixed amount for the two boss levels
	 * and nothing for any other level.
	 *
	 * @param level
	 *            Level that was cleared.
	 * @param practiceMode
	 *            Whether this is a standalone boss challenge.
	 * @return Diamonds to add to the pending total.
	 */
	static int levelClearDiamonds(final int level, final boolean practiceMode) {
		if (!practiceMode)
			return level;
		if (level == 5)
			return BOSS_PRACTICE_LEVEL_5_DIAMONDS;
		if (level == 10)
			return BOSS_PRACTICE_LEVEL_10_DIAMONDS;
		return 0;
	}

	/** Achievements of a normal-play clear. Boss practice records none. */
	private void recordLevelClearAchievements() {
		showUnlockedAchievements(Core.getAchievementManager()
				.recordFlawlessLevelCompleted(this.tookDamage));
		showUnlockedAchievement(Core.getAchievementManager()
				.recordLevelCompleted(this.level));

		showUnlockedAchievement(Core.getAchievementManager()
				.recordLevelCompleted(
						this.level,
						Core.getShipId(this.ship.getType()),
						true));

		// Last level cleared alive: the game is beaten.
		if (this.level == Core.getNumLevels())
			showUnlockedAchievement(Core.getAchievementManager()
					.recordGameWon(Core.getSelectedShipId()));
	}

	/**
	 * Ends the screen after the finish delay, once no achievement popup is
	 * showing or waiting.
	 */
	private void closeScreenWhenDone() {
		if (this.levelFinished && this.screenFinishedCooldown.checkFinished()
				&& this.unlockedAchievement == null
				&& this.achievementPopupQueue.isEmpty())
			this.isRunning = false;
	}

	/**
	 * Starts the game over sequence: the player ship explodes, then after a
	 * pause the remaining enemies shrink away row by row.
	 * AUTHORED BY: VFX TEAM (Effection)
	 * Any further inquiries please contact us.
	 */
	private void startGameOverSequence() {
		SoundManager.getInstance().stopBgm();
		SoundManager.getInstance().playSfx(Sound.GAME_OVER);
		this.levelFinished = true;
		this.gameOverActive = true;
		this.gameOverSkipGate.close();

		// Shows the player ship explosion; it stays since the ship is no
		// longer updated.
		this.ship.update();

		BulletPool.recycle(this.bullets);
		this.bullets.clear();
		this.meteors.clear(); // VFX TEAM (Effection):

		// Clears explosions left from enemies shot just before.
		if (this.enemyShipFormation != null)
			this.enemyShipFormation.removeDestroyed();
		this.shrinkingEnemies = new LinkedHashMap<EnemyShip, Long>();
		if (this.midBoss != null)
			this.midBoss.destroy();

		this.gameOverRowInterval = GAME_OVER_ROW_INTERVAL_START;
		this.gameOverRowCooldown = Core.getCooldown(GAME_OVER_PAUSE);
		this.gameOverRowCooldown.reset();
		this.logger.info("Game over, starting disappear sequence.");
	}

	/**
	 * Makes the next enemy row start shrinking, speeding up after each row,
	 * shows the game over banner once no enemies are left, then ends the
	 * screen.
	 * AUTHORED BY: VFX TEAM (Effection)
	 * Any further inquiries please contact us.
	 */
	private void updateGameOverSequence() {
		long now = System.currentTimeMillis();
		if (this.showGameOverText) {
			if (now - this.gameOverBannerStart
					>= getGameOverFadeStart() + GAME_OVER_FADE_DURATION)
				this.isRunning = false;
			return;
		}

		// Clears a bonus ship explosion (shot just before game over) after
		// its usual time, as gameplay does, since that update no longer runs.
		if (this.enemyShipSpecial != null
				&& this.enemyShipSpecial.isDestroyed()
				&& this.enemyShipSpecialExplosionCooldown.checkFinished())
			this.enemyShipSpecial = null;

		// Removes enemies that finished shrinking.
		Iterator<Long> starts = this.shrinkingEnemies.values().iterator();
		while (starts.hasNext())
			if (now - starts.next() >= GAME_OVER_SHRINK_DURATION)
				starts.remove();

		if (!this.gameOverRowCooldown.checkFinished())
			return;

		List<EnemyShip> row = this.enemyShipFormation == null
				? java.util.Collections.<EnemyShip>emptyList()
				: this.enemyShipFormation.removeBottomRow();
		if (!row.isEmpty()) {
			for (EnemyShip enemyShip : row)
				this.shrinkingEnemies.put(enemyShip, now);
			this.gameOverRowCooldown = Core.getCooldown(
					this.gameOverRowInterval);
			this.gameOverRowCooldown.reset();
			this.gameOverRowInterval = Math.max(GAME_OVER_ROW_INTERVAL_MIN,
					this.gameOverRowInterval - GAME_OVER_ROW_INTERVAL_STEP);
		} else if (this.enemyShipSpecial != null
				&& !this.enemyShipSpecial.isDestroyed()) {
			// The bonus ship sits above the formation, so it goes last.
			this.shrinkingEnemies.put(this.enemyShipSpecial, now);
			this.enemyShipSpecial = null;
		} else if (this.shrinkingEnemies.isEmpty()) {
			// Short beat on the empty screen before the banner.
			if (this.gameOverLastEnemyGone == 0)
				this.gameOverLastEnemyGone = now;
			if (now - this.gameOverLastEnemyGone >= GAME_OVER_LAST_ROW_HOLD) {
				this.enemyShipSpecial = null;
				this.showGameOverText = true;
				this.gameOverBannerStart = now;
			}
		}
	}

	/**
	 * Draws the enemies shrinking and fading away on game over.
	 * AUTHORED BY: VFX TEAM (Effection)
	 * Any further inquiries please contact us.
	 */
	private void drawShrinkingEnemies() {
		long now = System.currentTimeMillis();
		for (Map.Entry<EnemyShip, Long> entry
				: this.shrinkingEnemies.entrySet()) {
			double progress = (double) (now - entry.getValue())
					/ GAME_OVER_SHRINK_DURATION;
			drawManager.drawEntityShrunk(entry.getKey(), 1 - progress);
		}
	}

	/**
	 * Gets the time, from the banner start, when the fade to black begins.
	 * AUTHORED BY: VFX TEAM (Effection)
	 * Any further inquiries please contact us.
	 *
	 * @return Milliseconds after the banner starts.
	 */
	private int getGameOverFadeStart() {
		return GAME_OVER_TEXT.length() * GAME_OVER_TYPE_INTERVAL
				+ GAME_OVER_BLINK_COUNT * GAME_OVER_BLINK_INTERVAL * 2
				+ GAME_OVER_TEXT_HOLD;
	}

	/**
	 * Draws the game over banner: typed out letter by letter, then blinking,
	 * then the screen fades to black.
	 * AUTHORED BY: VFX TEAM (Effection)
	 * Any further inquiries please contact us.
	 */
	private void drawGameOverSequence() {
		long elapsed = System.currentTimeMillis() - this.gameOverBannerStart;
		int typeTime = GAME_OVER_TEXT.length() * GAME_OVER_TYPE_INTERVAL;
		int blinkTime = GAME_OVER_BLINK_COUNT * GAME_OVER_BLINK_INTERVAL * 2;

		if (elapsed < typeTime) {
			drawManager.drawGameOverBanner(this, GAME_OVER_TEXT,
					(int) (elapsed / GAME_OVER_TYPE_INTERVAL) + 1);
		} else {
			long blinkElapsed = elapsed - typeTime;
			boolean visible = blinkElapsed >= blinkTime
					|| (blinkElapsed / GAME_OVER_BLINK_INTERVAL) % 2 == 1;
			if (visible)
				drawManager.drawGameOverBanner(this, GAME_OVER_TEXT,
						GAME_OVER_TEXT.length());
		}

		long fadeElapsed = elapsed - getGameOverFadeStart();
		if (fadeElapsed > 0)
			drawManager.drawFadeOverlay(this, (int) (fadeElapsed * 255
					/ GAME_OVER_FADE_DURATION));
	}

	/**
	 * Handles cursor movement and selection while the pause menu is open.
	 */
	private void updatePauseMenu() {
		// Read every frame so a release during the cooldown is still seen.
		boolean confirmPressed = this.pauseConfirmGate.accept(
				inputManager.isKeyDown(KeyEvent.VK_SPACE));
		if (!this.pauseSelectionCooldown.checkFinished())
			return;

		if (inputManager.isKeyDown(KeyEvent.VK_UP)
				|| inputManager.isKeyDown(KeyEvent.VK_W)) {
			this.pauseSelection = this.pauseSelection.previous();
			this.pauseSelectionCooldown.reset();
		} else if (inputManager.isKeyDown(KeyEvent.VK_DOWN)
				|| inputManager.isKeyDown(KeyEvent.VK_S)) {
			this.pauseSelection = this.pauseSelection.next();
			this.pauseSelectionCooldown.reset();
		} else if (confirmPressed) {
			this.pauseSelectionCooldown.reset();
			confirmPauseSelection();
		}
	}

	/**
	 * Carries out whichever pause menu option the cursor was on.
	 */
	private void confirmPauseSelection() {
		switch (this.pauseSelection) {
			case RESUME:
				resumeGameplay();
				break;
			case RESTART:
				restartLevel();
				break;
			case QUIT:
				// Ends the screen at once. Core sees isQuitToMenu() and goes
				// back to the main menu without the score screen.
				this.quitToMenu = true;
				this.isRunning = false;
				break;
			default:
				break;
		}
	}

	/** Resumes the level without consuming the boss's warning time. */
	private void resumeGameplay() {
		if (this.paused && this.midBoss instanceof FinalBoss) {
			((FinalBoss) this.midBoss).resumeAfterPause(
					System.currentTimeMillis() - this.pauseStartedAt);
		}
		// HUD responses resume with their remaining time.
		if (this.paused)
			this.hudFeedback.resumeAfterPause(
					System.currentTimeMillis() - this.pauseStartedAt);
		// Item timers (Boost, drops) skip the paused time too (HW-68).
		this.items.resumeAfterPause();
		this.paused = false;
		this.pauseStartedAt = 0;
	}

	/**
	 * Restarts the current level: score, lives, bullets shot, ships
	 * destroyed and pending diamonds go back to what they were when the
	 * level began, and every on-screen element is rebuilt from scratch.
	 */
	private void restartLevel() {
		this.score = this.initialScore;
		this.lives = this.initialLives;
		this.bulletsShot = this.initialBulletsShot;
		this.shipsDestroyed = this.initialShipsDestroyed;
		this.pendingDiamonds = this.initialPendingDiamonds;
		refundCoinsCollectedThisLevel();
		this.tookDamage = false; // a restarted level can still be flawless
		this.levelFinished = false;
		initialize();
		this.paused = false;
	}

	/**
	 * Draws the elements associated with the screen.
	 */
	private void draw() {
		drawManager.initDrawing(this);
		drawManager.drawLevelBackground(this, this.level);

		// Ship, enemies, bullets and falling coins are hidden while
		// paused, so the pause menu isn't cluttered by the frozen
		// battlefield behind it - only the top HUD stays visible.
		if (!this.paused)
			drawBattlefield();

		// Points popups (above the dim, under the HUD). AUTHORED BY: VFX TEAM (Effection)
		drawManager.drawPointsEffect(this, this.pointsEffect);

		drawHud();

		if (this.paused)
			drawPauseOverlay();
		if (!this.paused && stageIntroActive())
			drawStageIntroOverlay();
		drawGameOverLayer();

		// Draw the notification after every gameplay and HUD element.
		if (this.unlockedAchievement != null)
			drawManager.drawAchievementUnlocked(this, this.unlockedAchievement,
					System.currentTimeMillis() - this.achievementPopupStartedAt,
					ACHIEVEMENT_POPUP_INTERVAL, ACHIEVEMENT_POPUP_SLIDE_IN,
					ACHIEVEMENT_POPUP_SLIDE_OUT);

		drawManager.completeDrawing(this);
	}

	/**
	 * Draws the game world: everything that shakes with the screen, with
	 * the damage dim between the fighters and the pickups.
	 */
	private void drawBattlefield() {
		// Screen shake: move game world only. AUTHORED BY: VFX TEAM (Effection)
		this.screenShake.update();
		drawManager.setWorldOffset(this.screenShake.getOffsetX(),
				this.screenShake.getOffsetY());

		drawPlayerShip();
		drawEnemies();

		// Hit sparkles move with the game world.
		drawManager.drawParticles(this, this.particles,
				SEPARATION_LINE_HEIGHT);
		drawManager.drawLightningChain(this.lightningChain);

		drawBullets();
		// Stop shake offset before full-screen dim.
		drawManager.setWorldOffset(0, 0);
		// Damage dim (under HUD, so score/lives stay bright). AUTHORED BY: VFX TEAM (Effection)
		drawManager.drawDamageDim(this, this.damageDim);

		// Coins are part of the game world, so they shake too.
		drawManager.setWorldOffset(this.screenShake.getOffsetX(),
				this.screenShake.getOffsetY());
		for (Coin coin : this.coins)
			drawManager.drawCoin(coin, coin.getPositionX(),
					coin.getPositionY());
		this.meteors.draw(drawManager); // VFX TEAM (Effection): draws the meteor and its diamonds
		drawManager.drawItemDrops(this.items); // Item System (Team CS)
		// HUD must stay still: remove shake offset.
		drawManager.setWorldOffset(0, 0);
	}

	/** Draws the player ship with its trail, warp and shield effects. */
	private void drawPlayerShip() {
		// Warp In draws the ship itself while it beams in. AUTHORED BY: VFX TEAM (Effection)
		boolean warping = this.warpIn != null
				&& this.warpIn.update(this.ship, this.lives > 0);
		drawGhostTrail(warping);
		if (!warping)
			drawShipBody();
		drawManager.drawWarpIn(this.warpIn, this.ship,
				this.skin.colorAt(System.currentTimeMillis()),
				SEPARATION_LINE_HEIGHT);
		if (this.warpIn != null && this.warpIn.takeImpact())
			this.screenShake.trigger();
		drawManager.drawItemShield(this.ship, this.items); // Item System (Team CS)
	}

	/**
	 * Ghost Trail behind the ship, gone once the level ends (game over or
	 * level clear). AUTHORED BY: VFX TEAM (Effection)
	 *
	 * @param warping
	 *            Whether the ship is still beaming in.
	 */
	private void drawGhostTrail(final boolean warping) {
		if (this.ghostTrail == null)
			return;
		if (this.levelFinished || warping)
			this.ghostTrail.clear();
		else
			this.ghostTrail.draw(drawManager, this.ship,
					this.skin.colorAt(System.currentTimeMillis()),
					engine.GhostTrail.isBoosting(this.items));
	}

	/** Draws the ship itself, blinking after a hit that left lives. */
	private void drawShipBody() {
		if (this.ship.isDestroyed() && this.lives > 0) {
			// A hit that was not the last life: the ship blinks
			// instead of showing the wreck, since it comes back.
			if (RespawnBlink.isVisible(System.currentTimeMillis()
					- this.shipHitAt))
				drawManager.drawSprite(this.ship.getIdleSprite(),
						this.ship.getPositionX(),
						this.ship.getPositionY(), this.ship.getColor());
		} else
			drawManager.drawEntity(this.ship, this.ship.getPositionX(),
					this.ship.getPositionY());
	}

	/** Draws the bonus ship and the boss or the formation. */
	private void drawEnemies() {
		if (this.enemyShipSpecial != null)
			drawManager.drawEntity(this.enemyShipSpecial,
					this.enemyShipSpecial.getPositionX(),
					this.enemyShipSpecial.getPositionY());

		if (this.midBoss != null) {
			if (this.midBoss.isVisible())
				drawManager.drawEntity((Entity) this.midBoss,
						this.midBoss.getPositionX(), this.midBoss.getPositionY());
			this.midBoss.drawWarnings(drawManager);
		} else {
			this.enemyShipFormation.draw();
		}
	}

	/** Draws every bullet, with a comet trail on the player's. */
	private void drawBullets() {
		for (Bullet bullet : this.bullets) {
			// Comet trail, player bullets only. AUTHORED BY: VFX TEAM (Effection)
			if (this.cometTrailOn && bullet.getSpeed() < 0)
				drawManager.drawBulletTrail(bullet);
			drawManager.drawEntity(bullet, bullet.getPositionX(),
					bullet.getPositionY());
		}
	}

	/** Draws the top bar and the overlays that belong to it. */
	private void drawHud() {
		// Interface.
		long hudNow = this.paused ? this.pauseStartedAt
				: System.currentTimeMillis();
		this.hudFeedback.observe(this.score, this.lives, hudNow);
		drawManager.drawScore(this, this.score,
				this.hudFeedback.scoreGlow(hudNow));
		drawManager.drawLives(this, this.lives,
				this.hudFeedback.lostLifeIndex(hudNow),
				this.hudFeedback.lostLifeAlpha(hudNow));
		drawManager.drawLevel(this, this.level);
		// One row (HW-118): coins and diamonds sit small, left of the score.
		drawManager.drawHudCurrency(this, CurrencyManager.getInstance()
				.getCoins(), engine.DiamondManager.getInstance()
				.getDiamonds(), this.score);
		drawManager.drawHudSeparator(this, SEPARATION_LINE_HEIGHT - 1);
		drawManager.drawItemHud(this, this.items); // Item System (Team CS)
		// Boss health bar: fixed overlay a row below the item HUD slots
		// (y 43-59, Team CS), so the two never collide.
		drawManager.drawBossHealthBar(this, this.midBoss, 64);
		// Low-health glitch (covers game + HUD). AUTHORED BY: VFX TEAM (Effection)
		this.glitch.setEnabled(this.lowHealthActive && !this.levelFinished);
		drawManager.drawGlitch(this, this.glitch);
	}

	/** Draws the pause menu and its key hint. */
	private void drawPauseOverlay() {
		String[] options = { PauseOption.RESUME.getLabel(),
				PauseOption.RESTART.getLabel(),
				PauseOption.QUIT.getLabel() };
		drawManager.drawPauseMenu(this, options,
				this.pauseSelection.ordinal());
		drawManager.drawKeyHints(this,
				"w+s/arrows move, space select, p resume");
	}

	/** Draws the stage banner shown while a level starts. */
	private void drawStageIntroOverlay() {
		drawManager.drawStageIntro(this, this.level, this.bonusLife);
		drawManager.drawHorizontalLine(this, this.height / 2 - this.height
				/ 12);
		drawManager.drawHorizontalLine(this, this.height / 2 + this.height
				/ 12);
		drawManager.drawItemHint(this, this.items); // Item System (Team CS)
		drawManager.drawKeyHints(this, "p pause");
	}

	/** Game over animation. AUTHORED BY: VFX TEAM (Effection) */
	private void drawGameOverLayer() {
		if (this.shrinkingEnemies != null)
			drawShrinkingEnemies();
		if (this.showGameOverText)
			drawGameOverSequence();
		if (this.gameOverActive && !this.paused)
			drawManager.drawKeyHints(this, "space skip to results");
	}

	/**
	 * Scatters sparkles from the center of a destroyed ship.
	 * Must be called BEFORE the ship is destroyed, while its position and
	 * size are still valid.
	 * AUTHORED BY: VFX TEAM (Effection)
	 *
	 * @param ship
	 *            Ship that was destroyed.
	 */
	private void spawnSparkles(final EnemyShip ship) {
		float centerX = ship.getPositionX() + ship.getWidth() / 2f;
		float centerY = ship.getPositionY() + ship.getHeight() / 2f;
		for (int i = 0; i < 14; i++) {
			Color color = SPARKLE_COLORS[(int) (Math.random()
					* SPARKLE_COLORS.length)];
			this.particles.add(new Particle(centerX, centerY, color));
		}
	}

	/**
	 * Throws debris pieces out of an exploding ship or boss. They share the
	 * sparkle list, so they are moved, drawn and removed the same way.
	 *
	 * @param entity
	 *            Ship or boss that exploded.
	 * @param count
	 *            Number of debris pieces.
	 */
	private void spawnDebris(final Entity entity, final int count) {
		float centerX = entity.getPositionX() + entity.getWidth() / 2f;
		float centerY = entity.getPositionY() + entity.getHeight() / 2f;
		for (int i = 0; i < count; i++)
			this.particles.add(Particle.debris(centerX, centerY,
					entity.getColor(), this.debrisRandom));
	}

	/**
	 * Moves the sparkles and removes the ones that faded away or left the
	 * play area. Called every frame, outside the levelFinished gate, so
	 * sparkles keep fading after a level ends instead of piling up.
	 * Removal happens after the update loop, never during iteration.
	 * AUTHORED BY: VFX TEAM (Effection)
	 */
	private void updateParticles() {
		for (Particle particle : this.particles)
			particle.update();
		this.particles.removeIf(particle -> particle.isDead()
				|| !particle.isInside(0, SEPARATION_LINE_HEIGHT,
				this.width, this.height));
	}

	/**
	 * Cleans bullets that go off screen.
	 */
	private void cleanBullets() {
		Set<Bullet> recyclable = new HashSet<Bullet>();
		for (Bullet bullet : this.bullets) {
			bullet.update();
			if (bullet.getPositionY() < SEPARATION_LINE_HEIGHT
					|| bullet.getPositionY() > this.height
					|| bullet.getPositionX() + bullet.getWidth() < 0
					|| bullet.getPositionX() > this.width)
				recyclable.add(bullet);
		}
		this.bullets.removeAll(recyclable);
		BulletPool.recycle(recyclable);
	}

	/**
	 * Manages collisions between bullets and ships.
	 */
	private void manageCollisions() {
		Set<Bullet> recyclable = new HashSet<Bullet>();
		for (Bullet bullet : this.bullets) {
			if (bullet.getSpeed() > 0) {
				if (checkCollision(bullet, this.ship) && !this.levelFinished) {
					recyclable.add(bullet);
					if (!this.ship.isDestroyed()
							&& !this.items.tryBlockHit()) { // Shield item (Team CS)
						this.ship.destroy();
						this.shipHitAt = System.currentTimeMillis();
						spawnDebris(this.ship, SHIP_DEBRIS);
						this.lives--;
                        PlayerSounds.playHit(this.lives); // <-- Ajout du son
						this.tookDamage = true; // Survivor tiers (Mantis)
						GameEvents.emit(GameEvents.Type.PLAYER_HIT, this.lives); // AUTHORED BY: VFX TEAM (Effection)
						this.logger.info("Hit on player ship, " + this.lives
								+ " lives remaining.");
					}
				}
			} else {
				if (this.level == 5 || this.level == 10) {
					if (this.midBoss != null
							&& !this.midBoss.isDestroyed()
							&& checkCollision(bullet, (Entity) this.midBoss)) {
						this.score += this.midBoss.manageCollisionsBoss(bullet);
						if (!this.midBoss.isDestroyed())
							((Entity) this.midBoss).flash();
						if (this.midBoss.isDestroyed()) {
							this.shipsDestroyed++;
							this.screenShake.trigger();
							spawnDebris((Entity) this.midBoss, BOSS_DEBRIS);
							showUnlockedAchievement(Core.getAchievementManager()
									.recordBossDefeated());
							showUnlockedAchievement(Core.getAchievementManager()
									.recordEnemyDefeated());
						}
						recyclable.add(bullet);
					}
				} else {
					for (EnemyShip enemyShip : this.enemyShipFormation) {
						if (!enemyShip.isDestroyed()
								&& checkCollision(bullet, enemyShip)) {
							recyclable.add(bullet);
							// Surviving hits consume the bullet without awarding kill rewards.
							if (!enemyShip.takeDamage(1)) {
								SoundManager.getInstance().playSfx(Sound.ENEMY_HIT);
								continue;
							}
							this.score += this.items.scoreFor(enemyShip.getPointValue());
							this.shipsDestroyed++;
							spawnSparkles(enemyShip);
							this.enemyShipFormation.destroy(enemyShip);
							if (this.lightningOn) // Lightning Chain. AUTHORED BY: VFX TEAM (Effection)
								this.lightningChain.onKill(
										enemyShip.getPositionX() + enemyShip.getWidth() / 2,
										enemyShip.getPositionY() + enemyShip.getHeight() / 2,
										aliveEnemyCenters());
							this.screenShake.trigger();
							this.pointsEffect.spawn(
									enemyShip.getPositionX() + enemyShip.getWidth() / 2,
									enemyShip.getPositionY() + enemyShip.getHeight() / 2,
									enemyShip.getPointValue());
							queueScoreBoostPopup(enemyShip, false); // Item System (Team CS)
							maybeDropCoin(enemyShip);
							this.items.onEnemyDefeated(enemyShip, false);
							showUnlockedAchievement(Core.getAchievementManager()
									.recordEnemyDefeated());
							recyclable.add(bullet);
						}
					}
				}
				if (this.enemyShipSpecial != null
						&& !this.enemyShipSpecial.isDestroyed()
						&& checkCollision(bullet, this.enemyShipSpecial)) {
					this.score += this.items.scoreFor(this.enemyShipSpecial.getPointValue()); // score boost (Team CS)
					this.shipsDestroyed++;
					spawnSparkles(this.enemyShipSpecial); // AUTHORED BY: VFX TEAM (Effection)
					this.enemyShipSpecial.destroy();
					this.screenShake.trigger();
					// Bonus points popup. AUTHORED BY: VFX TEAM (Effection)
					this.pointsEffect.spawnBonus(
							this.enemyShipSpecial.getPositionX() + this.enemyShipSpecial.getWidth() / 2,
							this.enemyShipSpecial.getPositionY() + this.enemyShipSpecial.getHeight() / 2,
							this.enemyShipSpecial.getPointValue());
					queueScoreBoostPopup(this.enemyShipSpecial, true); // Item System (Team CS)
					dropCoin(this.enemyShipSpecial, BONUS_COIN_VALUE);
					this.items.onEnemyDefeated(this.enemyShipSpecial, true);
					showUnlockedAchievement(Core.getAchievementManager()
							.recordEnemyDefeated());
					this.enemyShipSpecialExplosionCooldown.reset();
					recyclable.add(bullet);
				}
				// Bonus meteor: only player bullets hit it. VFX TEAM (Effection)
				if (!recyclable.contains(bullet) && this.meteors.tryHit(bullet))
					recyclable.add(bullet);
			}
		}
		this.bullets.removeAll(recyclable);
		BulletPool.recycle(recyclable);
	}

	/**
	 * @return Centers of all enemies that are still alive.
	 *         AUTHORED BY: VFX TEAM (Effection)
	 */
	private java.util.List<java.awt.Point> aliveEnemyCenters() {
		java.util.List<java.awt.Point> centers = new java.util.ArrayList<java.awt.Point>();
		for (EnemyShip e : this.enemyShipFormation)
			if (!e.isDestroyed())
				centers.add(new java.awt.Point(e.getPositionX() + e.getWidth() / 2,
						e.getPositionY() + e.getHeight() / 2));
		return centers;
	}

	/**
	 * Rolls the coin-drop chance for a just-destroyed regular enemy and, if
	 * it succeeds, drops a coin at its position. A coin does not drop on
	 * every kill on purpose: see {@link CoinDropManager} for why.
	 *
	 * @param destroyedEnemy
	 *            Enemy ship that was just destroyed.
	 */
	private void maybeDropCoin(final EnemyShip destroyedEnemy) {
		if (this.coinDropManager.rollForDrop())
			dropCoin(destroyedEnemy, COIN_VALUE);
	}

	/**
	 * Drops a coin worth the given value from the center of a destroyed
	 * enemy. Used directly for the special ship, which always pays out.
	 *
	 * @param destroyedEnemy
	 *            Enemy ship that was just destroyed.
	 * @param value
	 *            Coins awarded when the coin is collected.
	 */
	private void dropCoin(final EnemyShip destroyedEnemy, final int value) {
		this.coins.add(CoinPool.getCoin(
				destroyedEnemy.getPositionX() + destroyedEnemy.getWidth() / 2,
				destroyedEnemy.getPositionY() + destroyedEnemy.getHeight() / 2,
				value));
	}

	/**
	 * Moves falling coins, hands coins touched by the ship to the
	 * CurrencyManager, updates coins collected in the current run, and recycles coins that leave the screen.
	 */
	private void updateCoins() {
		Set<Coin> recyclable = new HashSet<Coin>();
		for (Coin coin : this.coins) {
			coin.update();
			if (this.lives > 0 && !this.ship.isDestroyed()
					&& checkCollision(coin, this.ship)) {
				CurrencyManager.getInstance().addCoins(coin.getValue());
				this.coinsCollectedThisLevel += coin.getValue();
				this.coinsCollected += coin.getValue();
				recyclable.add(coin);
				this.logger.info("Coin collected, balance: "
						+ CurrencyManager.getInstance().getCoins());
			} else if (coin.getPositionY() > this.height) {
				recyclable.add(coin);
			}
		}
		this.coins.removeAll(recyclable);
		CoinPool.recycle(recyclable);
	}

	/**
	 * Undoes this attempt's coin income when the level is restarted, the
	 * same way score and pending diamonds go back to their starting values,
	 * and returns coins still falling to the pool instead of dropping them.
	 * Never takes more than the current balance, so it can't go negative.
	 */
	private void refundCoinsCollectedThisLevel() {
		CurrencyManager wallet = CurrencyManager.getInstance();
		int refund = Math.min(this.coinsCollectedThisLevel, wallet.getCoins());
		if (refund > 0) {
			wallet.trySpend(refund);
			this.logger.info("Level restarted, took back " + refund
					+ " coins, balance: " + wallet.getCoins());
		}
		// The restarted level's coins no longer count toward the run total.
		this.coinsCollected = Math.max(0,
				this.coinsCollected - this.coinsCollectedThisLevel);
		this.coinsCollectedThisLevel = 0;
		CoinPool.recycle(this.coins);
		this.coins.clear();
	}

	/**
	 * Collects every coin still on screen at once, used when the level is
	 * cleared so drops from the last enemies aren't lost.
	 */
	private void collectRemainingCoins() {
		if (this.coins.isEmpty())
			return;
		int total = 0;
		for (Coin coin : this.coins)
			total += coin.getValue();
		CurrencyManager.getInstance().addCoins(total);
		this.coinsCollectedThisLevel += total;
		this.coinsCollected += total;
		this.logger.info("Level cleared, collected " + total
				+ " remaining coins, balance: "
				+ CurrencyManager.getInstance().getCoins());
		CoinPool.recycle(this.coins);
		this.coins.clear();
	}

	/**
	 * Uses an item slot when its number key is pressed (Team CS). Key 1 is
	 * the first slot; holding a key uses the slot only once.
	 */
	private void useItemSlots() {
		int slots = Math.min(this.itemSlotKeysHeld.length,
				this.items.api().getView().slots.size());
		for (int slot = 0; slot < slots; slot++) {
			boolean down = inputManager.isKeyDown(KeyEvent.VK_1 + slot);
			if (down && !this.itemSlotKeysHeld[slot])
				this.items.useSlot(slot);
			this.itemSlotKeysHeld[slot] = down;
		}
	}

	/**
	 * While a score boost is on, the normal points popup shows the base
	 * points and a second popup with the extra points follows a moment
	 * later, a little lower (Team CS). The score itself already includes
	 * the extra points.
	 *
	 * @param enemy
	 *            Enemy that was just destroyed.
	 * @param bonusShip
	 *            Whether it is the bonus ship (uses its own popup style).
	 */
	private void queueScoreBoostPopup(final EnemyShip enemy,
									  final boolean bonusShip) {
		int extra = this.items.scoreBonus(enemy.getPointValue());
		if (extra <= 0)
			return;
		this.scoreBoostPopups.add(new long[] {
				System.currentTimeMillis() + SCORE_BOOST_POPUP_DELAY,
				enemy.getPositionX() + enemy.getWidth() / 2,
				enemy.getPositionY() + enemy.getHeight() / 2
						+ SCORE_BOOST_POPUP_OFFSET_Y, extra,
				bonusShip ? 1 : 0 });
	}

	/** Shows the queued score boost popups whose time has come (Team CS). */
	private void showScoreBoostPopups() {
		long now = System.currentTimeMillis();
		Iterator<long[]> iterator = this.scoreBoostPopups.iterator();
		while (iterator.hasNext()) {
			long[] popup = iterator.next();
			if (popup[0] > now)
				continue;
			if (popup[4] == 1)
				this.pointsEffect.spawnBonus((int) popup[1], (int) popup[2],
						(int) popup[3]);
			else
				this.pointsEffect.spawn((int) popup[1], (int) popup[2],
						(int) popup[3]);
			iterator.remove();
		}
	}

	/**
	 * Takes this frame's item events (Team CS) so they don't pile up. The
	 * item system logs them itself; sound and effects can hook in here.
	 */
	private void handleItemEvents() {
		for (ItemEvent event : this.items.drainEvents()) {
			if (event.type == EventType.ITEM_COLLECTED
					|| event.type == EventType.ITEM_USED)
				ItemSounds.play(event.itemId);
		}
	}

	/**
	 * Displays a popup when an enemy defeat unlocks an achievement.
	 *
	 * @param achievement Newly unlocked achievement, if any.
	 */
	private void showUnlockedAchievement(final Achievement achievement) {
		if (achievement != null)
			this.achievementPopupQueue.add(achievement);
	}

	/** Queues every achievement unlocked by one completed level. */
	private void showUnlockedAchievements(
			final List<Achievement> unlockedAchievements) {
		this.achievementPopupQueue.addAll(unlockedAchievements);
	}

	/** Advances the unlock-popup queue without interrupting gameplay. */
	private void updateAchievementPopup() {
		if (this.unlockedAchievement == null) {
			startNextAchievementPopup();
			return;
		}

		if (System.currentTimeMillis() - this.achievementPopupStartedAt
				>= ACHIEVEMENT_POPUP_INTERVAL) {
			this.unlockedAchievement = null;
			startNextAchievementPopup();
		}
	}

	/** Starts the next queued unlock notification, if there is one. */
	private void startNextAchievementPopup() {
		if (!this.achievementPopupQueue.isEmpty()) {
			this.unlockedAchievement = this.achievementPopupQueue.remove();
			this.achievementPopupStartedAt = System.currentTimeMillis();
		}
	}

	/**
	 * Checks if two entities are colliding.
	 *
	 * @param a
	 *            First entity, the bullet.
	 * @param b
	 *            Second entity, the ship.
	 * @return Result of the collision test.
	 */
	private boolean checkCollision(final Entity a, final Entity b) {
		// Calculate center point of the entities in both axis.
		int centerAX = a.getPositionX() + a.getWidth() / 2;
		int centerAY = a.getPositionY() + a.getHeight() / 2;
		int centerBX = b.getPositionX() + b.getWidth() / 2;
		int centerBY = b.getPositionY() + b.getHeight() / 2;
		// Calculate maximum distance without collision.
		int maxDistanceX = a.getWidth() / 2 + b.getWidth() / 2;
		int maxDistanceY = a.getHeight() / 2 + b.getHeight() / 2;
		// Calculates distance.
		int distanceX = Math.abs(centerAX - centerBX);
		int distanceY = Math.abs(centerAY - centerBY);

		return distanceX < maxDistanceX && distanceY < maxDistanceY;
	}

	/**
	 * @return Whether the player quit the run from the pause menu.
	 */
	public final boolean isQuitToMenu() {
		return this.quitToMenu;
	}

	/**
	 * Returns a GameState object representing the status of the game.
	 *
	 * @return Current game state.
	 */
	public final GameState getGameState() {
		return new GameState(this.level, this.score, this.lives,
				this.bulletsShot, this.shipsDestroyed, this.pendingDiamonds,
				this.levelsCompletedRun, this.coinsCollected);
	}
}
