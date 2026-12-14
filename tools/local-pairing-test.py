"""Temporary LAN test for Nuvio's local plugin persistence. No credentials."""
import ipaddress
import json
import secrets
import socket
from http.server import BaseHTTPRequestHandler, HTTPServer
from urllib.parse import urlsplit

tv_ip = str(ipaddress.IPv4Address(input("IP adresa TV boxu (z Nuvio QR obrazovky): ").strip()))
with socket.socket(socket.AF_INET, socket.SOCK_DGRAM) as sock:
    sock.connect((tv_ip, 9))
    host = sock.getsockname()[0]
marker = secrets.token_hex(4).upper()
manifest = {
    "name": "FastShare Direct - local test",
    "version": "0.1.0",
    "scrapers": [{
        "id": "fsd-local-persistence-" + marker.lower(),
        "name": "FSD Local Test",
        "description": "Local persistence test without credentials",
        "version": "0.1.0",
        "author": "FastShare Direct",
        "supportedTypes": ["movie", "tv"],
        "filename": "providers/local.js",
        "enabled": True,
        "formats": ["mp4"],
        "supportsExternalPlayer": True
    }]
}
script = """
function getStreams() {
    var crypto = "unavailable";
    try {
        var c = require("crypto-js");
        var key = c.enc.Hex.parse("000102030405060708090a0b0c0d0e0f");
        var iv = c.enc.Hex.parse("101112131415161718191a1b1c1d1e1f");
        var enc = c.AES.encrypt("FSD-TEST", key, {iv:iv});
        var dec = c.AES.decrypt(enc, key, {iv:iv}).toString(c.enc.Utf8);
        crypto = dec === "FSD-TEST" && typeof c.HmacSHA256 === "function" ? "OK" : "FAIL";
    } catch(e) { crypto = "unavailable"; }
    return [{name:"FSD Local Test",title:"MARKER __MARKER__ | CryptoJS:"+crypto,
      url:"https://developer.mozilla.org/shared-assets/videos/flower.mp4"}];
}
module.exports={getStreams:getStreams};
""".replace("__MARKER__", marker)
payloads = {
    "/manifest.json": ("application/json", json.dumps(manifest).encode("utf-8")),
    "/providers/local.js": ("application/javascript", script.encode("utf-8"))
}

class Handler(BaseHTTPRequestHandler):
    def respond(self, send_body):
        if self.client_address[0] != tv_ip:
            self.send_error(403)
            return
        entry = payloads.get(urlsplit(self.path).path)
        if entry is None:
            self.send_error(404)
            return
        kind, data = entry
        self.send_response(200)
        self.send_header("Content-Type", kind)
        self.send_header("Content-Length", str(len(data)))
        self.send_header("Cache-Control", "no-store")
        self.end_headers()
        if send_body:
            self.wfile.write(data)

    def do_GET(self):
        self.respond(True)

    def do_HEAD(self):
        self.respond(False)

with HTTPServer((host, 0), Handler) as server:
    print("\nV Nuvio pridaj URL:")
    print("http://%s:%s/manifest.json" % (host, server.server_port))
    print("Ocakavany marker:", marker)
    print("Pristup povoleny iba pre TV:", tv_ip)
    print("Po uspesnom teste ukonci server cez Ctrl+C.")
    try:
        server.serve_forever()
    except KeyboardInterrupt:
        print("\nServer ukonceny.")
