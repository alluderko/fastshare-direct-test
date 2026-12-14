// Diagnostic only. No account data, no search, no authentication.
async function getStreams(tmdbId, mediaType, season, episode) {
  var status = 'nedostupne';
  try {
    var response = await fetch('https://fastshare.cz/', {method: 'GET'});
    status = 'HTTP ' + String(response.status);
  } catch (e) {
    status = 'chyba siete';
  }
  console.log('[FastShare Direct test] ' + status);
  return [{
    name: 'FastShare Direct TEST',
    title: 'DIAGNOSTIKA: ' + status + ' | Big Buck Bunny (testovacie video)',
    url: 'https://storage.googleapis.com/gtv-videos-bucket/sample/BigBuckBunny.mp4',
    quality: '720p'
  }];
}
module.exports = { getStreams: getStreams };
