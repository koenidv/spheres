// Google only allows signing in from addresses it knows, and http://localhost:5000 is the local one on its list.
// The AirPlay receiver of macOS uses that port as well, but leaves localhost to whoever asks for it by name.
if (config.devServer) {
    config.devServer.port = 5000;
    config.devServer.host = "::1";
    // Being offline isn't worth covering the whole page
    config.devServer.client = { ...config.devServer.client, overlay: { errors: true, warnings: false, runtimeErrors: false } };
}
