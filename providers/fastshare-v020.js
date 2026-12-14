var CONFIG_URL = "https://raw.githubusercontent.com/alluderko/fastshare-direct-test/refs/heads/main/settings.json";
var API_URL = "https://fastshare.cz/api/api_json2.php";

async function getStreams(tmdbId, mediaType, season, episode) {
    var config = { revision: 0, testQuery: "Big Buck Bunny", showSecondTest: true };
    var configStatus = "DEFAULT";
    var apiStatus = "chyba siete";
    try {
        var c = await fetch(CONFIG_URL + "?t=" + Date.now(), { method: "GET" });
        configStatus = "HTTP " + c.status;
        if (c.status === 200) {
            var data = JSON.parse(await c.text());
            if (data && typeof data === "object" && !Array.isArray(data)) {
                if (typeof data.revision === "number" && isFinite(data.revision)) config.revision = data.revision;
                if (typeof data.testQuery === "string" && data.testQuery.trim()) config.testQuery = data.testQuery.trim().slice(0, 100);
                if (typeof data.showSecondTest === "boolean") config.showSecondTest = data.showSecondTest;
                configStatus = "OK";
            } else configStatus = "neplatna konfiguracia";
        }
    } catch (e) { configStatus = "chyba konfiguracie"; }
    try {
        var r = await fetch(API_URL + "?process=search&term=" + encodeURIComponent(config.testQuery) + "&page=1", { method: "GET" });
        apiStatus = "HTTP " + r.status;
        if (r.status === 200) {
            var body = await r.text();
            try {
                var parsed = JSON.parse(body);
                if (Array.isArray(parsed)) apiStatus += " | JSON pole: " + parsed.length;
                else if (parsed && typeof parsed === "object") apiStatus += " | JSON objekt: " + Object.keys(parsed).slice(0, 6).join(", ").slice(0, 90);
                else apiStatus += " | JSON hodnota";
            } catch (e) { apiStatus += " | nie JSON"; }
        }
    } catch (e) { apiStatus = "chyba siete alebo odpovede"; }
    var streams = [{
        name: "FastShare Direct V3",
        title: "API: " + apiStatus + " | CFG: " + configStatus + " r" + config.revision,
        url: "https://developer.mozilla.org/shared-assets/videos/flower.mp4"
    }];
    if (config.showSecondTest) streams.push({
        name: "FastShare Direct V3",
        title: "CFG TEST | r" + config.revision + " | " + config.testQuery,
        url: "https://archive.org/download/BigBuckBunny_124/Content/big_buck_bunny_720p_surround.mp4",
        quality: "720p"
    });
    return streams;
}
module.exports = { getStreams: getStreams };
