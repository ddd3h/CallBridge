package jp.callbridge.s24;

import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;
import java.util.concurrent.TimeUnit;

/** The daily update check. Not persisted: the app, the listener and package updates register it again. */
public final class UpdateJob extends JobService {
    static final int ID=4201;
    static void schedule(Context c){
        JobScheduler jobs=c.getSystemService(JobScheduler.class);
        if(jobs==null)return;
        if(!Prefs.is(c,Prefs.AUTO_UPDATE)){jobs.cancel(ID);return;}
        if(jobs.getPendingJob(ID)!=null)return;
        jobs.schedule(new JobInfo.Builder(ID,new ComponentName(c,UpdateJob.class))
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setPeriodic(TimeUnit.HOURS.toMillis(24),TimeUnit.HOURS.toMillis(6))
                .build());
    }
    @Override public boolean onStartJob(JobParameters params){
        if(!Prefs.is(this,Prefs.AUTO_UPDATE))return false;
        return Updater.check(this,true,retry->jobFinished(params,retry));
    }
    @Override public boolean onStopJob(JobParameters params){return true;}
}
