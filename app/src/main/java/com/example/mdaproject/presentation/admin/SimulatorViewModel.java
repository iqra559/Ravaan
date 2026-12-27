package com.example.mdaproject.presentation.admin;

import android.app.Application;
import android.os.SystemClock;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.mdaproject.RavaanApp;
import com.example.mdaproject.data.remote.FleetPublisher;
import com.example.mdaproject.data.repository.FleetRepository;
import com.example.mdaproject.domain.simulation.BusFrame;
import com.example.mdaproject.domain.simulation.SimulationEngine;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/**
 * The simulator. One background thread owns every field below the executor: it moves the buses about
 * once a second and publishes them every five seconds. Nothing here runs on the main thread.
 */
public class SimulatorViewModel extends AndroidViewModel {

    enum State { STOPPED, STARTING, RUNNING, PAUSED }

    enum Problem { NONE, NO_DATA, NETWORK, SCHEDULER_GAP, WRITE_FAILED }

    /** What the screen shows. */
    static final class Status {
        State state = State.STOPPED;
        Problem problem = Problem.NONE;
        String errorDetail;
        boolean connected;
        /** Wall-clock time of the last write the server accepted, or 0. */
        long lastPublishAt;
        final List<Service> services = new ArrayList<>();
    }

    static final class Service {
        String routeId;
        String serviceType;
        int buses;
        int moving;
        int waiting;
    }

    private static final long TICK_MS = 1_000;
    private static final long PUBLISH_MS = 5_000;
    /** A tick later than this means the phone paused us; do not jump the buses ahead. */
    private static final long MAX_GAP_MS = 5_000;
    private static final long WRITE_TIMEOUT_MS = 10_000;

    private final MutableLiveData<Status> status = new MutableLiveData<>(new Status());
    private final ScheduledExecutorService executor = Executors.newSingleThreadScheduledExecutor();
    private final FleetRepository repository;

    // Owned by the executor thread.
    private FleetPublisher publisher;
    private ScheduledFuture<?> ticker;
    private FleetRepository.Fleet fleet;
    private SimulationEngine engine;
    private State state = State.STOPPED;
    private Problem problem = Problem.NONE;
    private String errorDetail;
    private String pauseReason = "USER";
    private boolean connected;
    private String sessionId = UUID.randomUUID().toString();
    private long frameSequence;
    private long lastTick;
    private long lastPublishStart;
    private long lastPublishAt;
    /** Identifies the write in flight, so a late answer to a dropped one is ignored. */
    private int writeId;
    private boolean writing;
    private boolean publishAgain;
    private Runnable afterStop;

    public SimulatorViewModel(@NonNull Application application) {
        super(application);
        repository = new FleetRepository(
                ((RavaanApp) application).getContainer().getDatabase());
    }

    LiveData<Status> getStatus() {
        return status;
    }

    // Called from the main thread; each one is queued on the simulator thread.

    void screenShown() {
        run(() -> {
            if (publisher == null) {
                publisher = new FleetPublisher();
                publisher.listen(value -> run(() -> connectionChanged(value)));
            }
            loadFleet();
            if (ticker == null) {
                ticker = executor.scheduleWithFixedDelay(
                        this::tick, TICK_MS, TICK_MS, TimeUnit.MILLISECONDS);
            }
            post();
        });
    }

    /** Leaving the screen or the app pauses the buses: there is no background simulation. */
    void screenHidden() {
        run(() -> {
            if (state == State.RUNNING) {
                pauseNow(Problem.NONE, "DASHBOARD_EXIT");
            } else if (state == State.STARTING) {
                state = State.PAUSED;
                pauseReason = "DASHBOARD_EXIT";
                publish();
            }
            if (ticker != null) {
                ticker.cancel(false);
                ticker = null;
            }
        });
    }

    void start() {
        run(() -> {
            if (state != State.STOPPED || !connected || !loadFleet()) {
                post();
                return;
            }
            engine = new SimulationEngine(fleet.lines, fleet.buses);
            sessionId = UUID.randomUUID().toString();
            frameSequence = 0;
            state = State.STARTING;
            problem = Problem.NONE;
            // The buses begin moving once the server has accepted the first frame.
            publish();
            post();
        });
    }

    void pause() {
        run(() -> {
            if (state == State.RUNNING) {
                pauseNow(Problem.NONE, "USER");
            }
        });
    }

    void resume() {
        run(() -> {
            if (state != State.PAUSED || !connected) {
                return;
            }
            state = State.RUNNING;
            problem = Problem.NONE;
            lastTick = SystemClock.elapsedRealtime();
            publish();
            post();
        });
    }

    /** Ends the session and removes the buses from the database, then runs {@code done}. */
    void stop(@Nullable Runnable done) {
        run(() -> {
            engine = null;
            state = State.STOPPED;
            problem = Problem.NONE;
            if (connected && loadFleet()) {
                afterStop = done;
                publish();
            } else if (done != null) {
                done.run();
            }
            post();
        });
    }

    // Simulator thread only.

    private boolean loadFleet() {
        if (fleet == null) {
            fleet = repository.load();
        }
        problem = fleet == null ? Problem.NO_DATA
                : problem == Problem.NO_DATA ? Problem.NONE : problem;
        return fleet != null;
    }

    private void tick() {
        long now = SystemClock.elapsedRealtime();
        if (state == State.RUNNING) {
            long elapsed = now - lastTick;
            lastTick = now;
            if (elapsed > MAX_GAP_MS) {
                pauseNow(Problem.SCHEDULER_GAP, "SCHEDULER_GAP");
                return;
            }
            engine.tick(elapsed);
        }
        if (writing && now - lastPublishStart > WRITE_TIMEOUT_MS) {
            writing = false;
            writeId++;
            publisher.dropPendingWrites();
            writeFailed("timeout");
        } else if (!writing && (state == State.RUNNING || state == State.PAUSED)
                && now - lastPublishStart >= PUBLISH_MS) {
            // Also while paused, so passengers see "paused" rather than "offline".
            publish();
        }
        post();
    }

    private void pauseNow(Problem why, String reason) {
        state = State.PAUSED;
        problem = why;
        pauseReason = reason;
        publish();
        post();
    }

    private void connectionChanged(boolean value) {
        boolean lost = connected && !value;
        connected = value;
        if (lost && state != State.STOPPED) {
            state = State.PAUSED;
            pauseReason = "NETWORK";
            problem = Problem.NETWORK;
            writing = false;
            publishAgain = false;
            writeId++;
            publisher.dropPendingWrites();
        }
        if (lost && afterStop != null) {
            // Do not leave sign-out waiting for an answer that will not come.
            writing = false;
            publishAgain = false;
            writeId++;
            publisher.dropPendingWrites();
            afterStop.run();
            afterStop = null;
        }
        post();
    }

    /** At most one write at a time; a request during a write sends the newest state afterwards. */
    private void publish() {
        if (publisher == null || fleet == null || !connected) {
            return;
        }
        if (writing) {
            publishAgain = true;
            return;
        }
        FleetPublisher.Update update = new FleetPublisher.Update();
        boolean stopped = state == State.STOPPED;
        update.state = stopped ? "STOPPED" : state == State.PAUSED ? "PAUSED" : "RUNNING";
        update.pauseReason = state == State.PAUSED ? pauseReason : null;
        update.sessionId = sessionId;
        update.routeDataVersion = fleet.routeDataVersion;
        update.frameSequence = ++frameSequence;
        update.configuredBusCount = fleet.buses.size();
        update.buses = engine == null ? Collections.emptyList() : engine.snapshot();
        update.routeIds = fleet.routeIds;

        writing = true;
        lastPublishStart = SystemClock.elapsedRealtime();
        int id = ++writeId;
        publisher.publish(update, error -> run(() -> written(id, error)));
    }

    private void written(int id, @Nullable String error) {
        if (id != writeId) {
            return;
        }
        writing = false;
        if (error != null) {
            writeFailed(error);
        } else {
            lastPublishAt = System.currentTimeMillis();
            errorDetail = null;
            if (state == State.STARTING) {
                state = State.RUNNING;
                lastTick = SystemClock.elapsedRealtime();
            }
        }
        if (publishAgain) {
            publishAgain = false;
            publish();
        } else if (state == State.STOPPED && afterStop != null) {
            afterStop.run();
            afterStop = null;
        }
        post();
    }

    private void writeFailed(String detail) {
        errorDetail = detail;
        problem = Problem.WRITE_FAILED;
        if (state == State.STARTING) {
            state = State.STOPPED;
            engine = null;
        } else if (state == State.RUNNING) {
            state = State.PAUSED;
            pauseReason = "ERROR";
        }
        if (afterStop != null) {
            afterStop.run();
            afterStop = null;
        }
        post();
    }

    private void post() {
        Status next = new Status();
        next.state = state;
        next.problem = problem;
        next.errorDetail = errorDetail;
        next.connected = connected;
        next.lastPublishAt = lastPublishAt;
        if (fleet != null) {
            List<BusFrame> frames =
                    engine == null ? Collections.emptyList() : engine.snapshot();
            for (String[] pair : fleet.services) {
                Service service = new Service();
                service.routeId = pair[0];
                service.serviceType = pair[1];
                service.buses = fleet.busCount(pair[0], pair[1]);
                for (BusFrame frame : frames) {
                    if (frame.routeId.equals(pair[0]) && frame.serviceType.equals(pair[1])) {
                        if (frame.status == BusFrame.Status.MOVING) {
                            service.moving++;
                        } else {
                            service.waiting++;
                        }
                    }
                }
                next.services.add(service);
            }
        }
        status.postValue(next);
    }

    private void run(Runnable task) {
        try {
            executor.execute(task);
        } catch (RejectedExecutionException e) {
            // The screen is gone; a late answer from Firebase has nothing left to update.
        }
    }

    @Override
    protected void onCleared() {
        run(() -> {
            if (publisher != null) {
                publisher.close();
            }
        });
        executor.shutdown();
    }
}
