package local.launchskip;
public final class LocalApp extends android.app.Application {
    @Override public void onCreate(){
        super.onCreate();
        Config.refresh(this);
    }
}
