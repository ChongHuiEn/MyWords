# MyWords V1 physical-device UAT

Run the [final V1 build](V1_FINAL_RELEASE.md#launch-and-rollback) on the Mac and keep the terminal open. Use fictional inputs on both phones. Each tester should run a separate copy or test one at a time because a V1 server uses one local demo profile. Record the phone model, OS and browser versions, build hash, and observed result for each row.

## Android Chrome over USB

Connect the phone by USB, enable USB debugging, and approve the Mac on the phone. In desktop Chrome, open `chrome://inspect/#devices`, enable USB device discovery, and forward phone port **18120** to **127.0.0.1:18120** on the Mac. Open `http://localhost:18120/` in Android Chrome. Chrome treats loopback as a secure context. The phone may request Chrome's microphone permission as well as permission for the page. Remove the forward and turn off USB debugging when finished. [Chrome USB port forwarding](https://developer.chrome.com/docs/devtools/remote-debugging/local-server/)

## iPhone Safari over private HTTPS

Use a trusted private Wi-Fi network that permits devices to reach one another. Keep Java on loopback. A temporary Caddy relay gives Safari a trusted HTTPS origin and requires a test password. Use a random test-only password. Keep the relay on the Mac's private address and avoid router port forwarding or public tunnels.

On the Mac, with Caddy 2.8 or newer, create a temporary directory for the relay and set its dedicated paths. Replace the example IP with the Mac's private Wi-Fi address. Run `caddy hash-password` and paste the resulting hash as indicated. [Caddy HTTPS](https://caddyserver.com/docs/automatic-https) · [Caddy authentication](https://caddyserver.com/docs/caddyfile/directives/basic_auth)

```sh
mywords_relay=$(mktemp -d)
cd "$mywords_relay"
export XDG_DATA_HOME="$mywords_relay/data" XDG_CONFIG_HOME="$mywords_relay/config"
export MYWORDS_TEST_IP=192.168.1.25
caddy hash-password
export MYWORDS_TEST_HASH='<paste the generated hash here>'
```

Save the following as `Caddyfile` in that directory. The relay converts only POST requests from its exact HTTPS origin into the local Java origin. The session cookie remains HttpOnly and SameSite and gains Secure on HTTPS. [Caddy matchers](https://caddyserver.com/docs/caddyfile/matchers) · [Caddy reverse proxy](https://caddyserver.com/docs/caddyfile/directives/reverse_proxy)

```caddyfile
{
    admin off
    auto_https disable_redirects
    skip_install_trust
}

(v1_upstream) {
    header_up Host 127.0.0.1:18120
    header_up -Authorization
    header_down Referrer-Policy same-origin
    header_down Set-Cookie "^(.+)$" "$1; Secure"
}

https://{$MYWORDS_TEST_IP}:19443 {
    bind {$MYWORDS_TEST_IP}
    tls internal
    basic_auth {
        tester {$MYWORDS_TEST_HASH}
    }
    @sameOriginPost {
        method POST
        header Origin https://{$MYWORDS_TEST_IP}:19443
    }
    handle @sameOriginPost {
        reverse_proxy 127.0.0.1:18120 {
            import v1_upstream
            header_up Origin http://127.0.0.1:18120
        }
    }
    @read method GET HEAD
    handle @read {
        reverse_proxy 127.0.0.1:18120 {
            import v1_upstream
        }
    }
    handle {
        respond 403
    }
}
```

1. Run `caddy run --config Caddyfile --adapter caddyfile`. Transfer only the generated public root certificate from `$XDG_DATA_HOME/caddy/pki/authorities/local/root.crt` to the iPhone, for example by AirDrop.
2. Install the certificate profile. In **Settings → General → About → Certificate Trust Settings**, enable full trust for this temporary root. Open `https://<Mac-private-IP>:19443/` in Safari, sign in as `tester`, and allow local network or microphone access if asked. A certificate warning means trust or the IP needs correcting. [Apple certificate instructions](https://support.apple.com/en-us/102390)
3. When finished, stop the relay and Java. Remove the temporary certificate profile from the iPhone and discard the relay directory with its private CA key. Clear the browser's site data if desired.

## Manual checklist

| Check | Accept when |
| --- | --- |
| Microphone allow and deny | Talk starts recording only after consent. Stop talking posts one clip. Review English, Malay, Mandarin and a natural mixed phrase. Denial returns to editable Type. |
| Heard, Edit, and Use my words | Correct any missed cue. Speak the reviewed wording exactly. Try “Tak sakit lah, just tired” and a fictional quantity. |
| Playback controls | Tap a card once, stop mid-sentence, and tap to replay. Tap two cards quickly and then Stop. Only the latest un-stopped selection can play. Try again, Talk again, Not right, and Undo work without unexpected speech. |
| Voice settings | Male is initial on a fresh origin. Read the first-use notice and choose the natural voice. Preview both voices, choose Female, refresh, and confirm Female and speech permission both persist. Turn off Natural Malaysian voice, refresh, and confirm device playback. Compare pace, pronunciation and Quick Needs aloud. |
| Attention | Listen from a short distance, then stop the chime. Repeat with silent mode, volume changes and Bluetooth disconnected. Note what actually plays. |
| Idle homepage | Check four Quick Needs rows in order: Help / Urgent help, Water / Food, Toilet / Pain, Yes / No. With regular text, check whether the entire page fits with browser toolbars visible. On short screens and with the largest text setting, scroll to reach the last row. Type `tired need rest` to check that rest is still available through sentence suggestions. |
| Manual Urgent help | Verify both help tiles. Start Urgent help while speech or the chime is active and check that only the local alert plays. Tap again to stop. Repeat without internet, at a comfortable volume, and record actual audibility and wording for the selected language and voice. |
| Accessibility | Test portrait at the narrowest width, dark theme, largest text, reduced motion and all interface languages. Controls remain legible, reachable and usable without horizontal scrolling. |
| Provider outage and recovery | Relaunch Java with `./run-v1.sh --offline` on the same port. Type `porridge`, exhaust its results, and check Edit, Talk again, Quick Needs and the chime. If a suitable downloaded device voice is missing, the chosen text stays visible. Relaunch normally and verify that previously granted speech consent restores online playback. |
| Lost connection to Mac | With the page loaded, disconnect the phone from the relay. Check visible own words and built-in Quick Needs. Reconnect and refresh. Java-backed phrases require the phone to reach the Mac. |

A downloaded system voice can still be unavailable to a particular browser. Record actual device, locale, silent-mode and audio-routing behavior. Keep phone recordings and screenshots local.
