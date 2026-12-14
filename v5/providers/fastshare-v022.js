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
function describeSearch(d) {
    var out=[];
    function walk(v,path,depth) {
        if(out.length>=8 || depth>3) return;
        if(Array.isArray(v)){
            var keys=v[0] && typeof v[0]==="object" && !Array.isArray(v[0]) ? Object.keys(v[0]).slice(0,12).join(",") : "";
            out.push(path+": "+v.length+" poloziek"+(keys?" | polia: "+keys:""));
        } else if(v && typeof v==="object") {
            var names=Object.keys(v);
            out.push(path+": objekt ["+names.slice(0,10).join(",")+"]");
            for(var i=0;i<names.length && out.length<8;i++){
                var k=names[i];
                if(v[k] && typeof v[k]==="object") walk(v[k],path+"."+k,depth+1);
            }
        } else {
            out.push(path+": "+(v===null?"null":typeof v));
        }
    }
    if(d && typeof d==="object" && Object.prototype.hasOwnProperty.call(d,"search")) walk(d.search,"search",0);
    else walk(d,"root",0);
    return out;
}

async function getStreams(tmdbId, mediaType, season, episode) {
    var stamp = new Date();
    var nonce = String(stamp.getTime()) + "-" + String(Math.random()).slice(2);
    var result = await Promise.all([readConfig("RAW",RAW,nonce,false),readConfig("REST",REST,nonce,true)]);
    var chosen = null;
    for (var i=0;i<result.length;i++) {
        if (result[i].config && (!chosen || result[i].config.revision >= chosen.config.revision)) chosen=result[i];
    }
    var cfg = chosen ? chosen.config : {revision:0,testQuery:"Big Buck Bunny",showSecondTest:true};
    var state = result[0].label+":"+result[0].status+" | "+result[1].label+":"+result[1].status;
    var api = "chyba siete";
    var details = [];
    try {
        var r = await fetch(FAST+"?process=search&term="+encodeURIComponent(cfg.testQuery)+"&page=1",{method:"GET"});
        api = "HTTP "+r.status;
        if (r.status === 200) {
            try {var d = JSON.parse(await r.text());details = describeSearch(d);api += " | JSON";} catch(e) {api += " | nie JSON";}
        }
    } catch(e) {}
    var streams=[{name:"FastShare Direct V5",title:state+" | vybrane r"+cfg.revision+" | "+stamp.toISOString().slice(11,19)+" UTC",url:"https://developer.mozilla.org/shared-assets/videos/flower.mp4"}];
    if(cfg.showSecondTest) streams.push({name:"FastShare Direct V5",title:"CFG r"+cfg.revision+" | "+cfg.testQuery+" | "+api,url:"https://archive.org/download/BigBuckBunny_124/Content/big_buck_bunny_720p_surround.mp4",quality:"720p"});
    for(var k=0;k<details.length;k++) {
        streams.push({name:"FastShare Direct V5",title:"API "+(k+1)+" | "+details[k],url:"https://developer.mozilla.org/shared-assets/videos/flower.mp4"});
    }
    return streams;
}
module.exports={getStreams:getStreams};
