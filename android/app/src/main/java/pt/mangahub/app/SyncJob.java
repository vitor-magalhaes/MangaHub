package pt.mangahub.app;

import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;

// Guarda capítulos com a app fechada. Só corre em Wi-Fi, e é o Android que
// decide o momento certo, para poupar bateria.
public class SyncJob extends JobService {

    private static final int PERIODIC = 1;
    private static final int NOW = 2;
    private static final long INTERVAL = 15 * 60_000L;

    static void schedule(Context context) {
        JobScheduler scheduler = context.getSystemService(JobScheduler.class);
        if (scheduler.getPendingJob(PERIODIC) == null) {
            scheduler.schedule(job(context, PERIODIC)
                    .setPeriodic(INTERVAL).setPersisted(true).build());
        }
    }

    // Continua uma sincronização que estava a meio quando a app foi fechada
    static void continueNow(Context context) {
        context.getSystemService(JobScheduler.class)
                .schedule(job(context, NOW).build());
    }

    private static JobInfo.Builder job(Context context, int id) {
        return new JobInfo.Builder(id, new ComponentName(context, SyncJob.class))
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_UNMETERED);
    }

    @Override
    public boolean onStartJob(JobParameters parameters) {
        new Thread(() -> {
            Server.get(this).getSync().run();
            jobFinished(parameters, false);
        }).start();
        return true;
    }

    @Override
    public boolean onStopJob(JobParameters parameters) {
        Server.get(this).getSync().cancel();
        return true;
    }
}
