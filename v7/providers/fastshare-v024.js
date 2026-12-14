var RAW = "https://raw.githubusercontent.com/alluderko/fastshare-direct-test/refs/heads/main/settings.json";
var REST = "https://api.github.com/repos/alluderko/fastshare-direct-test/contents/settings.json?ref=main";
var FAST = "https://fastshare.cz/api/api_json2.php";

function decodeBase64(s) {
    var alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/";
    var bits = 0, acc = 0, escaped = "";
    s = s.replace(/\s/g, "");
    for (var i = 0; i < s.length; i++) {
        if (s[i] === "=") break;
        var n = alphabet.indexOf(s[i]);
        if (n < 0) throw new Error("base64");
        acc = (acc << 6) | n; bits += 6;
        if (bits >= 8) {
            bits -= 8;
            var b = (acc >> bits) & 255;
            escaped += "%" + ("0" + b.toString(16)).slice(-2);
        }
    }
    return decodeURIComponent(escaped);
}
function parseConfig(body) {
    var d = JSON.parse(body);
    if (d && d.encoding === "base64" && typeof d.content === "string")
        d = JSON.parse(decodeBase64(d.content));
    if (!d || typeof d.revision !== "number" || !isFinite(d.revision) ||
        typeof d.testQuery !== "string" || !d.testQuery.trim() ||
        typeof d.showSecondTest !== "boolean") throw new Error("config");
    return {revision:d.revision, testQuery:d.testQuery.trim().slice(0,100), showSecondTest:d.showSecondTest};
}
async function readConfig(label, url, nonce, rest) {
    try {
        var headers = {"Cache-Control":"no-cache, no-store, max-age=0","Pragma":"no-cache"};
        if (rest) headers.Accept = "application/vnd.github.raw+json";
        var response = await fetch(url + (url.indexOf("?") >= 0 ? "&" : "?") + "_=" + nonce, {method:"GET",headers:headers});
        if (response.status !== 200) return {label:label,status:"HTTP "+response.status};
        var c = parseConfig(await response.text());
        return {label:label,status:"r"+c.revision,config:c};
    } catch (e) {return {label:label,status:"chyba"};}
}
function formEncode(q){return encodeURIComponent(q).replace(/%20/g,"+").replace(/[!'()*]/g,function(c){return "%"+c.charCodeAt(0).toString(16).toUpperCase();});}
function summarizeKodi(d){
    var s=d&&d.search;
    if(!s||typeof s!=="object")return "JSON bez search";
    var a=s.file;
    var n=Array.isArray(a)?a.length:(a&&typeof a==="object"?1:0);
    var total=typeof s.total==="number"||typeof s.total==="string"?String(s.total).slice(0,20):"?";
    var first=Array.isArray(a)?a[0]:a;
    var keys=first&&typeof first==="object"?Object.keys(first).slice(0,10).join(","):"";
    return "file:"+n+" | total:"+total+(keys?" | polia:"+keys:"");
}

async function probeKodi(host,q) {
    try {
        var url="https://"+host+"/api/api_kodi.php?process=search&pagination=200&term="+formEncode(q)+"&adult=false";
        var r=await fetch(url,{method:"GET",headers:{"Accept":"application/json","Cache-Control":"no-cache"}});
        var result="HTTP "+r.status;
        if(r.status===200){
            try {result+=" | "+summarizeKodi(JSON.parse(await r.text()));}
            catch(e){result+=" | nie JSON";}
        }
        return result;
    } catch(e){return "chyba siete";}
}
async function getStreams(tmdbId,mediaType,season,episode){
    var nonce=String(Date.now())+"-"+String(Math.random()).slice(2);
    var c=await Promise.all([readConfig("RAW",RAW,nonce,false),readConfig("REST",REST,nonce,true)]);
    var chosen=null;
    for(var i=0;i<c.length;i++) if(c[i].config&&(!chosen||c[i].config.revision>=chosen.revision)) chosen=c[i].config;
    var cfg=chosen||{revision:0,testQuery:"Big Buck Bunny"};
    var results=await Promise.all([probeKodi("fastshare.cz",cfg.testQuery),probeKodi("fastshare.cloud",cfg.testQuery)]);
    var titles=["KODI CZ | "+results[0],"KODI CLOUD | "+results[1],"CFG r"+cfg.revision+" | "+cfg.testQuery];
    return titles.map(function(t){return {name:"FastShare Direct V7",title:t,url:"https://developer.mozilla.org/shared-assets/videos/flower.mp4"};});
}
module.exports={getStreams:getStreams};
