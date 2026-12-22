package jp.callbridge.s24;

/** The release feed. build-local.sh can point a local test build elsewhere with CALLBRIDGE_UPDATE_URL. */
final class UpdateConfig {
    private UpdateConfig(){}
    static final String LATEST_URL="https://api.github.com/repos/ddd3h/CallBridge/releases/latest";
}
