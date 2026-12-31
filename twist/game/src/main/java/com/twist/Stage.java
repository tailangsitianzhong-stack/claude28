package com.twist;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Queue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.Semaphore;
import java.util.concurrent.SynchronousQueue;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Runs a script beside the game. The script has a thread of its own, but only ever runs while the game waits for it: at the end of a tick of the
 * client. While a film is made, the server makes one tick for each of the client's.
 */
final class Stage {
	private static final Object NEXT = new Object();
	private final SynchronousQueue<Object> toScript = new SynchronousQueue<>();
	private final SynchronousQueue<Object> toGame = new SynchronousQueue<>();
	private final Queue<Runnable> onServer = new ConcurrentLinkedQueue<>();
	private final Semaphore may = new Semaphore(0);
	private final Semaphore did = new Semaphore(0);
	private volatile boolean together;
	private boolean started;
	private final Runnable script;

	Stage(Function<Stage, Runnable> script) {
		this.script = script.apply(this);
		NeoForge.EVENT_BUS.addListener(ClientTickEvent.Pre.class, event -> {
			if (together) {
				Minecraft.getInstance().packetProcessor().processQueuedPackets();
			}
		});
		NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, event -> turn());
		NeoForge.EVENT_BUS.addListener(ServerTickEvent.Pre.class, event -> {
			do {
				for (Runnable next = onServer.poll(); next != null; next = onServer.poll()) {
					next.run();
				}
			} while (together && !allowed());
		});
		NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, event -> {
			if (together) {
				did.release();
			}
		});
	}

	private boolean allowed() {
		try {
			return may.tryAcquire(2, TimeUnit.MILLISECONDS);
		} catch (InterruptedException e) {
			throw new IllegalStateException(e);
		}
	}

	/** The game's side. */
	private void turn() {
		if (!started) {
			if (Minecraft.getInstance().gui.overlay() != null || Minecraft.getInstance().gui.screen() == null) {
				return;
			}
			started = true;
			Thread thread = new Thread(() -> {
				take(toScript);
				try {
					script.run();
				} catch (Throwable e) {
					e.printStackTrace();
					System.out.println("[twist] FAILED " + e);
				}
				Runtime.getRuntime().halt(0);
			}, "script");
			thread.setDaemon(true);
			thread.start();
		}
		give(toScript, NEXT);
		while (true) {
			Object wish = take(toGame);
			if (wish == NEXT) {
				return;
			}
			((Runnable) wish).run();
		}
	}

	/** Lets the game go on for one tick. */
	void tick() {
		if (together) {
			may.release();
			while (true) {
				try {
					if (did.tryAcquire(20, TimeUnit.SECONDS)) {
						break;
					}
				} catch (InterruptedException e) {
					throw new IllegalStateException(e);
				}
				System.out.println("[twist] the server does not answer");
			}
			nap(4);
		}
		give(toGame, NEXT);
		take(toScript);
	}

	void ticks(int many) {
		for (int i = 0; i < many; i++) {
			tick();
		}
	}

	/** Server and client tick by tick together, or each by itself. */
	void together(boolean now) {
		if (now == together) {
			return;
		}
		may.drainPermits();
		did.drainPermits();
		together = now;
		if (now) {
			nap(120);
			did.drainPermits();
		}
	}

	/** Something in the client's own thread. */
	<T> T game(Supplier<T> what) {
		CompletableFuture<T> back = new CompletableFuture<>();
		give(toGame, (Runnable) () -> {
			try {
				back.complete(what.get());
			} catch (Throwable e) {
				back.completeExceptionally(e);
			}
		});
		return back.join();
	}

	void game(Runnable what) {
		game(() -> {
			what.run();
			return null;
		});
	}

	/** Something in the server's own thread. */
	<T> T server(Function<ServerPlayer, T> what) {
		MinecraftServer server = Minecraft.getInstance().getSingleplayerServer();
		CompletableFuture<T> back = new CompletableFuture<>();
		onServer.add(() -> {
			try {
				back.complete(what.apply(server.getPlayerList().getPlayers().isEmpty() ? null : server.getPlayerList().getPlayers().getFirst()));
			} catch (Throwable e) {
				back.completeExceptionally(e);
			}
		});
		return back.join();
	}

	/** Something in the server's next tick, without waiting for it. */
	void soon(java.util.function.Consumer<ServerPlayer> what) {
		MinecraftServer server = Minecraft.getInstance().getSingleplayerServer();
		onServer.add(() -> what.accept(server.getPlayerList().getPlayers().getFirst()));
	}

	/** Like typed into the chat, but nobody sees it. */
	void say(String command) {
		server(player -> {
			var source = player.createCommandSourceStack().withPermission(net.minecraft.server.permissions.LevelBasedPermissionSet.OWNER).withSuppressedOutput();
			player.level().getServer().getCommands().performPrefixedCommand(source, command);
			return null;
		});
	}

	static void nap(int ms) {
		try {
			Thread.sleep(ms);
		} catch (InterruptedException e) {
			throw new IllegalStateException(e);
		}
	}

	private static void give(SynchronousQueue<Object> to, Object what) {
		try {
			to.put(what);
		} catch (InterruptedException e) {
			throw new IllegalStateException(e);
		}
	}

	private static Object take(SynchronousQueue<Object> from) {
		try {
			return from.take();
		} catch (InterruptedException e) {
			throw new IllegalStateException(e);
		}
	}
}
