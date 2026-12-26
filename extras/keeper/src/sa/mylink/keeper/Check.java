package sa.mylink.keeper;

import android.app.job.JobParameters;
import android.app.job.JobService;

/** Runs a check off the main thread. Right after a restart the box's adb may not answer yet: tries for about 4 minutes. */
public class Check extends JobService {
    @Override public boolean onStartJob(final JobParameters params) {
        new Thread(new Runnable() {
            @Override public void run() {
                try { Awake.sync(Check.this); } catch (RuntimeException e) { }
                boolean retry = params.getJobId() == Keeper.JOB_NOW;
                for (int i = 0; i < (retry ? 12 : 1); i++) {
                    String r = Keeper.check(Check.this, false);
                    if (!r.startsWith("error") && !r.contains("airplay=later")) break;
                    try { Thread.sleep(20_000); } catch (InterruptedException e) { break; }
                }
                jobFinished(params, false);
            }
        }).start();
        return true;
    }

    @Override public boolean onStopJob(JobParameters params) { return false; }
}
