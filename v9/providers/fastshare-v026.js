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
function numberValue(v){if(v&&typeof v==="object")v=v.value;if(typeof v!=="number"&&typeof v!=="string")return null;if(typeof v==="string"&&!v.trim())return null;var n=Number(v);return isFinite(n)&&n>0?n:null;}
function normalizeFile(v){if(!v||typeof v!=="object"||typeof v.filename!=="string"||!v.filename.trim())return null;
var res=typeof v.resolution==="string"?v.resolution:"";var match=res.match(/(\d{2,5})\s*[x×]\s*(\d{2,5})/i);var h=match?Number(match[2]):null;if(!h){match=res.match(/\b(\d{3,4})p\b/i);h=match?Number(match[1]):null;}if(!h||h<100||h>8640)h=null;
var ext=v.filename.match(/\.([a-z0-9]{2,5})$/i);return {filename:v.filename,bytes:numberValue(v.data),seconds:numberValue(v.duration),height:h,video:!!(ext&&/^(mp4|mkv|avi|mov|webm|m4v|ts|wmv|mpg|mpeg)$/i.test(ext[1]))};}
function summarize(d){var s=d&&d.search;if(!s||typeof s!=="object")return "JSON bez search";var a=Array.isArray(s.file)?s.file:(s.file&&typeof s.file==="object"?[s.file]:[]);var valid=0,video=0,size=0,res=0,dur=0;for(var i=0;i<a.length;i++){var f=normalizeFile(a[i]);if(!f)continue;valid++;if(f.video)video++;if(f.bytes!==null)size++;if(f.height!==null)res++;if(f.seconds!==null)dur++;}
return "subory "+a.length+" | nazvy "+valid+" | video "+video+" | velkost "+size+" | rozlisenie "+res+" | trvanie "+dur;}

async function getStreams(tmdbId,mediaType,season,episode){
 var nonce=String(Date.now())+"-"+String(Math.random()).slice(2);
 var c=await Promise.all([readConfig("RAW",RAW,nonce,false),readConfig("REST",REST,nonce,true)]);
 var chosen=null;for(var i=0;i<c.length;i++) if(c[i].config&&(!chosen||c[i].config.revision>=chosen.revision)) chosen=c[i].config;
 var cfg=chosen||{revision:0,testQuery:"Big Buck Bunny"};
 var status="chyba siete",metadata="bez metadat";
 try{
 var r=await fetch("https://fastshare.cz/api/api_kodi.php?process=search&pagination=200&term="+formEncode(cfg.testQuery)+"&adult=false",{method:"GET",headers:{"Accept":"application/json","Cache-Control":"no-cache"}});
 status="HTTP "+r.status;if(r.status===200){try{metadata=summarize(JSON.parse(await r.text()));}catch(e){metadata="neplatne JSON";}}
 }catch(e){}
 var local = localConfig(typeof SCRAPER_SETTINGS==="object"?SCRAPER_SETTINGS:null);
 var storageType=typeof localStorage;
 var titles=["API "+status+" | CFG r"+cfg.revision,"META | "+metadata,"LOKALNE | test:"+(local.probe?"OK":"nenastaveny")+" | kvalita:"+local.quality+" | SK:"+local.sk+" CZ:"+local.cs+" | storage:"+storageType];
 return titles.map(function(t){return {name:"FastShare Direct V9",title:t,url:"https://developer.mozilla.org/shared-assets/videos/flower.mp4"};});
}
function onSettings(){
 return [
 {key:"account-info",type:"header",label:"FastShare Direct"},
 {key:"account-note",type:"info",label:"Diagnosticka verzia. Nezadavajte skutocne hesla ani tokeny."},
 {key:"settings-probe",type:"text",label:"Test lokalnej konfiguracie",description:"Zadajte iba fiktivnu hodnotu: FSD-TEST",defaultValue:"",placeholder:"FSD-TEST",isPassword:false},
 {key:"video-header",type:"header",label:"Preferencie videa"},
 {key:"min-quality",type:"select",label:"Minimalne rozlisenie",options:[{label:"Vsetky",value:"0"},{label:"720p",value:"720"},{label:"1080p",value:"1080"},{label:"2160p",value:"2160"}],defaultValue:"0"},
 {key:"prefer-sk",type:"toggle",label:"Preferovat slovensky zvuk",defaultValue:true},
 {key:"prefer-cs",type:"toggle",label:"Preferovat cesky zvuk",defaultValue:true}
 ];
}
function localConfig(s){
 s=s&&typeof s==="object"?s:{};
 var q=String(s["min-quality"]||"0");
 if(["0","720","1080","2160"].indexOf(q)<0)q="0";
 return {probe:s["settings-probe"]==="FSD-TEST",quality:Number(q),sk:typeof s["prefer-sk"]==="boolean"?s["prefer-sk"]:true,cs:typeof s["prefer-cs"]==="boolean"?s["prefer-cs"]:true};
}
module.exports={getStreams:getStreams,onSettings:onSettings};
