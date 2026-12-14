
async function getStreams(tmdbId, mediaType, season, episode) {
    var status = "nedostupne";

    try {
        var response = await fetch("https://fastshare.cz/", {
            method: "GET"
        });
        status = "HTTP " + String(response.status);
    } catch (e) {
        status = "chyba siete";
    }

    return [
        {
            name: "FastShare Direct TEST",
            title: "TEST 2A | " + status + " | Mozilla",
            url: "https://developer.mozilla.org/shared-assets/videos/flower.mp4"
        },
        {
            name: "FastShare Direct TEST",
            title: "TEST 2B | " + status + " | Archive.org",
            url: "https://archive.org/download/BigBuckBunny_124/Content/big_buck_bunny_720p_surround.mp4",
            quality: "720p"
        }
    ];
}

module.exports = { getStreams: getStreams };
