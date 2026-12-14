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
function summarize(d) {
    var s=d && d.search;
    if (!s || typeof s !== "object") return "JSON bez search";
    var n=Array.isArray(s.file)?s.file.length:(s.file && typeof s.file==="object"?1:0);
    var total=typeof s.total==="number" || typeof s.total==="string"?String(s.total).slice(0,20):"?";
    return "file:"+n+" | total:"+total;
}
async function probe(host,q) {
    try {
        var url="https://"+host+"/api/api_json2.php?process=search&term="+encodeURIComponent(q)+"&page=1";
        var r=await fetch(url,{method:"GET",headers:{"Accept":"application/json","Cache-Control":"no-cache"}});
        var result="HTTP "+r.status;
        if(r.status===200) {
            try {result+=" | "+summarize(JSON.parse(await r.text()));}
            catch(e){result+=" | nie JSON";}
        }
        return result;
    } catch(e){return "chyba siete";}
}
async function probeWeb(q) {
    try {
        var r=await fetch("https://fastshare.cloud/"+encodeURIComponent(q)+"/s",{method:"GET"});
        return "HTTP "+r.status;
    } catch(e){return "chyba siete";}
}
async function getStreams(tmdbId,mediaType,season,episode) {
    var nonce=String(Date.now())+"-"+String(Math.random()).slice(2);
    var c=await Promise.all([readConfig("RAW",RAW,nonce,false),readConfig("REST",REST,nonce,true)]);
    var chosen=null;
    for(var i=0;i<c.length;i++) if(c[i].config && (!chosen || c[i].config.revision>=chosen.revision)) chosen=c[i].config;
    var cfg=chosen||{revision:0,testQuery:"Big Buck Bunny"};
    var results=await Promise.all([probe("fastshare.cz",cfg.testQuery),probe("fastshare.cloud",cfg.testQuery),probeWeb(cfg.testQuery)]);
    var titles=["CZ API | "+results[0],"CLOUD API | "+results[1],"CLOUD WEB | "+results[2]+" | r"+cfg.revision+" | "+cfg.testQuery];
    return titles.map(function(t){return {name:"FastShare Direct V6",title:t,url:"https://developer.mozilla.org/shared-assets/videos/flower.mp4"};});
}
module.exports={getStreams:getStreams};
