def normalize_tg_version(value):
    match = re.search(r"\d+(?:\.\d+)+", str(value or ""))
    return match.group(0) if match else str(value or "").strip()


def parse_version_tuple(value):
    match = re.search(r"\d+(?:\.\d+)+", str(value or ""))
    if not match:
        return ()
    return tuple(int(part) for part in match.group(0).split("."))


def parse_release_tag(tag):
    raw = str(tag or "").strip()
    if raw[:1].lower() == "v":
        raw = raw[1:]
    match = re.match(r"^(.+)-(\d+(?:\.\d+)+)-(\d+(?:\.\d+)+)$", raw)
    if match:
        return {
            "tag": tag,
            "plugin": match.group(1),
            "min": match.group(2),
            "max": match.group(3),
            "range": True,
        }
    match = re.match(r"^(.+)-(\d+(?:\.\d+)+)$", raw)
    if match:
        return {
            "tag": tag,
            "plugin": match.group(1),
            "min": match.group(2),
            "max": match.group(2),
            "range": False,
        }
    return None


def release_matches_version(info, version):
    if not info:
        return False
    version_tuple = parse_version_tuple(version)
    min_tuple = parse_version_tuple(info.get("min"))
    max_tuple = parse_version_tuple(info.get("max"))
    if not version_tuple or not min_tuple or not max_tuple:
        return False
    return min_tuple <= version_tuple <= max_tuple


def release_plugin_version(tag):
    info = parse_release_tag(tag)
    return info.get("plugin") if info else None


def release_label(tag):
    info = parse_release_tag(tag)
    if not info:
        return str(tag or "")
    if info["min"] == info["max"]:
        return f"v{info['plugin']} ({info['min']})"
    return f"v{info['plugin']} ({info['min']}-{info['max']})"


def releases_for_version(releases, version):
    matched = []
    for rel in releases or []:
        info = parse_release_tag(rel.get("tag_name", ""))
        if release_matches_version(info, version):
            matched.append((rel, info))
    matched.sort(key=lambda item: parse_version_tuple(item[1].get("plugin")), reverse=True)
    return [item[0] for item in matched]


def build_available_tg_versions(releases, fetched_versions=None, current_tg=None):
    infos = []
    for rel in releases or []:
        info = parse_release_tag(rel.get("tag_name", ""))
        if info:
            infos.append(info)
    if not infos:
        return []

    candidates = set(fetched_versions or [])
    for info in infos:
        candidates.add(info["min"])
        candidates.add(info["max"])
    if current_tg:
        current_tuple = parse_version_tuple(current_tg)
        if current_tuple:
            candidates.add(".".join(str(part) for part in current_tuple))

    available = [v for v in candidates if any(release_matches_version(info, v) for info in infos)]
    available.sort(key=parse_version_tuple, reverse=True)
    return available


def fetch_telegram_versions(stop_below=None, max_pages=15):
    versions = set()
    before = None
    stop_tuple = parse_version_tuple(stop_below) if stop_below else ()
    headers = {"User-Agent": USER_AGENT}
    for _ in range(max_pages):
        url = "https://t.me/s/TAndroidAPK"
        if before is not None:
            url += f"?before={before}"
        try:
            r = requests.get(url, headers=headers, timeout=15)
            r.raise_for_status()
            html = r.text
        except Exception:
            break

        text = re.sub(r"<[^>]+>", " ", html)
        page_versions = re.findall(r"(\d+\.\d+\.\d+)\s*\(\d+\)", text)
        for version in page_versions:
            versions.add(version)

        if stop_tuple and any(parse_version_tuple(v) <= stop_tuple for v in page_versions):
            break

        post_ids = [int(pid) for pid in re.findall(r'data-post="TAndroidAPK/(\d+)"', html)]
        if not post_ids:
            break
        next_before = min(post_ids) - 1
        if next_before <= 0 or next_before == before:
            break
        before = next_before

    return sorted(versions, key=parse_version_tuple, reverse=True)


class Loader:
    def __init__(self, plugin: BasePlugin, activity: Activity):
        self.plugin = plugin
        self.activity = activity
        self.instance = None
        self.dex_loader = None

        base_cache = os.path.join(
            ApplicationLoader.applicationContext.getFilesDir().getAbsolutePath(),
            CACHE_DIR_NAME
        )
        self.config = Config(base_cache)
        self.channel = self.config.channel
        self.cache_dir = os.path.join(base_cache, self.channel)
        self.cache_file = os.path.join(self.cache_dir, "cached.dat")

        if not os.path.exists(self.cache_dir):
            os.makedirs(self.cache_dir)

    def _ensure_db_compatibility(self):
        # Only used when switching channels: a release DEX may be older than
        # the dev database schema. Regular launches must not rewrite the
        # version, otherwise every start forces a migration.
        try:
            if self.channel != "release":
                return
            db_path = os.path.join(
                ApplicationLoader.applicationContext.getFilesDir().getAbsolutePath(),
                "re_extera.db"
            )
            if not os.path.exists(db_path):
                return
            import sqlite3
            conn = sqlite3.connect(db_path)
            cur = conn.cursor()
            cur.execute("PRAGMA user_version")
            row = cur.fetchone()
            if row and row[0] > 9:
                self.plugin.log(f"Fixing DB user_version {row[0]} -> 9 for release channel")
                cur.execute("PRAGMA user_version = 9")
                conn.commit()
            conn.close()
        except Exception as e:
            self.plugin.log(f"DB compat check error: {e}")

    def _switch_cache(self, channel):
        self.channel = channel
        base_cache = os.path.join(
            ApplicationLoader.applicationContext.getFilesDir().getAbsolutePath(),
            CACHE_DIR_NAME
        )
        self.cache_dir = os.path.join(base_cache, channel)
        self.cache_file = os.path.join(self.cache_dir, "cached.dat")
        if not os.path.exists(self.cache_dir):
            os.makedirs(self.cache_dir)
        self._ensure_db_compatibility()

    def getInstance(self):
        if self.instance is None:
            try:
                if getattr(self, "dex_main_class", None) is not None:
                    method = self.dex_main_class.getMethod("getInstance")
                    self.instance = method.invoke(None)
                else:
                    method = find_class(CLASS_NAME).getClass().getMethod("getInstance")
                    self.instance = method.invoke(None)
            except Exception as e:
                self.plugin.log(f"Error getting instance: {e}")
        return self.instance

    def _load_dex_inmemory(self, bytesdex):
        buffer = ByteBuffer.wrap(bytesdex)
        loader = InMemoryDexClassLoader(
            buffer, ApplicationLoader.applicationContext.getClassLoader()
        )
        clazz = loader.loadClass(CLASS_NAME)
        return clazz, loader

    def _load_dex_from_file(self, dex_path):
        loader = DexClassLoader(
            dex_path,
            ApplicationLoader.applicationContext.getDir(DEX_OPT_DIR_NAME, 0).getAbsolutePath(),
            None,
            ApplicationLoader.applicationContext.getClassLoader()
        )
        clazz = loader.loadClass(CLASS_NAME)
        return clazz, loader

    def _call_start(self, clazz):
        try:
            start_method = clazz.getMethod("initAndStart")
            start_method.invoke(None)
            self.plugin.log("Called initAndStart")
        except Exception as e:
            self.plugin.log(f"initAndStart failed: {e}")
            has_init = False
            try:
                clazz.getMethod("initAndStart")
                has_init = True
            except Exception:
                has_init = False
            if not has_init:
                try:
                    # Fallback for older DEX versions
                    get_instance = clazz.getMethod("getInstance")
                    instance = get_instance.invoke(None)
                    start_method = clazz.getMethod("start")
                    start_method.invoke(instance)
                    self.plugin.log("Called start() via getInstance() fallback")
                except Exception as e2:
                    self.plugin.log(f"Fallback start failed: {e2}")

    def start_from_bytes(self, bytesdex):
        cache_dir = self.cache_dir
        dex_path = os.path.join(cache_dir, "classes.dex")

        try:
            if not os.path.exists(cache_dir):
                os.makedirs(cache_dir)
            with open(dex_path, 'wb') as f:
                f.write(bytesdex)
        except Exception as e:
            self.plugin.log(f"Failed to cache DEX to file: {e}")

        try:
            clazz, loader = self._load_dex_inmemory(bytesdex)
            self.dex_loader = loader
            self.dex_main_class = clazz
            self._call_start(clazz)
            self.plugin.log(f"Loaded {CLASS_NAME} (in-memory)")
            return
        except Exception as e:
            proxy_err = "proxy" in str(e).lower()
            self.plugin.log(f"InMemory load {'proxy issue' if proxy_err else 'failed'}: {e}")

        if os.path.exists(dex_path):
            try:
                clazz, loader = self._load_dex_from_file(dex_path)
                self.dex_loader = loader
                self.dex_main_class = clazz
                self._call_start(clazz)
                self.plugin.log(f"Loaded {CLASS_NAME} (from file)")
                return
            except Exception as e:
                self.plugin.log(f"File load also failed: {e}")

        self.plugin.log(f"DEX proxy unavailable — hooks from static init may still work")
        self.instance = None

    def open_settings(self):
        try:
            inst = self.getInstance()
            if inst:
                method = inst.getClass().getMethod("showSettings")
                method.invoke(inst)
        except Exception as e:
            self.plugin.log(f"Error opening settings: {e}")

    def unload(self):
        try:
            inst = self.getInstance()
            if inst:
                method = inst.getClass().getMethod("onUnload")
                method.invoke(inst)
                self.plugin.log("Unloaded successfully")
        except Exception as e:
            self.plugin.log(f"Error unloading: {e}")

    def _get_cached_version(self):
        try:
            inst = self.getInstance()
            if inst is None:
                return 0
            version_field = inst.getClass().getDeclaredField("VERSION_CODE")
            version_field.setAccessible(True)
            return int(version_field.get(None))
        except Exception as e:
            self.plugin.log(f"Error reading cached version: {e}")
            return 0

    def _check_dev_version(self, force=False):
        if not force and not self.config.can_check():
            self.plugin.log("Dev check skipped (rate limit cooldown)")
            self.config.last_error = "Rate limit: wait 1 min"
            return None, None
        try:
            self.config.mark_checked()
            headers = {"User-Agent": USER_AGENT}
            r = requests.get(DEV_API_URL, headers=headers, timeout=5)
            self.plugin.log(f"Dev API HTTP {r.status_code}")
            r.raise_for_status()
            data = r.json()
            runs = data.get("workflow_runs", [])
            if not runs:
                self.plugin.log("No successful dev runs found")
                return None, None

            run = runs[0]
            run_id = run.get("id", 0)
            self.plugin.log(f"Latest dev run: #{run_id}")
            dev_url = DEV_RUN_URL_TEMPLATE.format(run_id)
            return str(run_id), (dev_url, None)
        except Exception as e:
            self.plugin.log(f"Error checking dev version: {e}")
            return None, None

    def _version_candidates(self, raw):
        """Variants of the client version to try against release tags, most specific first."""
        candidates = []

        def add(value):
            value = str(value or "").strip()
            if value and value not in candidates:
                candidates.append(value)

        add(raw)
        add(raw.split("-")[0])
        add(raw.split(" ")[0])
        match = re.match(r"\d+(?:\.\d+)+", raw)
        if match:
            add(match.group(0))
        return candidates

    def _check_release_version(self, force=False):
        if not force and not self.config.can_check():
            self.plugin.log("Release check skipped (rate limit cooldown)")
            self.config.data["last_error"] = "Rate limit: wait 1 min"
            return None, None
        try:
            self.config.mark_checked()
            headers = {"User-Agent": USER_AGENT}
            r = requests.get(RELEASE_API_URL, headers=headers, timeout=5)
            self.plugin.log(f"Release API HTTP {r.status_code}")
            r.raise_for_status()
            releases = r.json()
            
            tg_version = str(BuildVars.BUILD_VERSION_STRING or "").strip()

            # Release tags use either the ranged scheme
            # v<plugin>-<min>-<max> or the legacy v<plugin>-<tg>.
            target_release = None
            for candidate in self._version_candidates(tg_version):
                for release in releases:
                    info = parse_release_tag(release.get("tag_name", ""))
                    if release_matches_version(info, candidate):
                        target_release = release
                        break
                if target_release:
                    break

            if not target_release:
                self.plugin.log(f"No release found for Telegram version {tg_version}")
                return "UNSUPPORTED_VERSION", None

            tag = target_release.get("tag_name", "")
            assets = target_release.get("assets", [])
            
            if not tag or not assets:
                self.plugin.log("No release assets found in target release")
                return None, None

            dex_url = None
            plugin_url = None
            for asset in assets:
                name = asset.get("name", "")
                if name.endswith(".dex"):
                    dex_url = asset.get("browser_download_url", "")
                elif name.endswith("loader.plugin"):
                    plugin_url = asset.get("browser_download_url", "")
                elif name.endswith(".elyx"):
                    plugin_url = asset.get("browser_download_url", "")
                    self.plugin._is_elyx_update = True
            if not dex_url:
                self.plugin.log(f"No .dex asset found in release {tag}")
                return None, None

            self.plugin.log(f"Latest release for TG {tg_version}: {tag}")
            return tag, (dex_url, plugin_url)
        except Exception as e:
            self.plugin.log(f"Error checking release version: {e}")
            return None, None

    def _needs_update(self, remote_version):
        cached = self.config.get_version(self.channel)
        self.plugin.log(f"Remote: {remote_version}, Cached: {cached}")
        if self.channel == "release":
            remote_info = parse_release_tag(remote_version)
            cached_info = parse_release_tag(cached)
            if (remote_info and cached_info
                    and remote_info.get("plugin") == cached_info.get("plugin")
                    and remote_info.get("min") == cached_info.get("min")):
                return False
        return str(remote_version) != str(cached)

    def _download_dev_dex(self, custom_url=None):
        url = custom_url if custom_url else DEV_ARTIFACT_URL
        self.plugin.log(f"Downloading dev DEX from {url}")
        r = requests.get(url, headers=DEV_DOWNLOAD_HEADERS, timeout=60)
        r.raise_for_status()
        with zipfile.ZipFile(io.BytesIO(r.content)) as zf:
            dex_path = next((n for n in zf.namelist() if n.endswith("classes.dex")), "classes.dex")
            dex_bytes = zf.read(dex_path)
            try:
                plugin_path = next((n for n in zf.namelist() if n.endswith("loader.plugin")), None)
                if not plugin_path:
                    plugin_path = next((n for n in zf.namelist() if n.endswith(".elyx")), None)
                    if plugin_path:
                        self.plugin._is_elyx_update = True
                if plugin_path:
                    plugin_bytes = zf.read(plugin_path)
                else:
                    plugin_bytes = None
            except Exception:
                plugin_bytes = None
        self.plugin.log(f"Downloaded {len(dex_bytes)} bytes from nightly.link")
        return dex_bytes, plugin_bytes

    def _download_release_dex(self, url):
        self.plugin.log(f"Downloading release DEX from {url}")
        headers = {"User-Agent": USER_AGENT}
        r = requests.get(url, headers=headers, timeout=60)
        r.raise_for_status()
        self.plugin.log(f"Downloaded {len(r.content)} bytes from releases")
        return r.content

    def download_and_cache(self, remote_version, urls):
        dex_url, plugin_url = urls
        plugin_bytes = None

        if self.channel == "dev":
            dex_bytes, plugin_bytes = self._download_dev_dex(dex_url)
        else:
            dex_bytes = self._download_release_dex(dex_url)
            if plugin_url:
                try:
                    headers = {"User-Agent": USER_AGENT}
                    r = requests.get(plugin_url, headers=headers, timeout=60)
                    r.raise_for_status()
                    plugin_bytes = r.content
                except Exception as e:
                    self.plugin.log(f"Failed to download release plugin: {e}")

        with open(self.cache_file, 'wb') as f:
            f.write(dex_bytes)
            
        local_dex_path = get_local_dex_path()
        if os.path.exists(local_dex_path):
            try:
                os.remove(local_dex_path)
                self.plugin.log("Removed local DEX because a new version was explicitly downloaded")
            except Exception as e:
                self.plugin.log(f"Failed to remove local DEX: {e}")

        if plugin_bytes:
            self._update_plugin_file(plugin_bytes)

        self.config.set_version(self.channel, remote_version)
        return dex_bytes

    def _update_plugin_file(self, plugin_bytes):
        try:
            if getattr(self.plugin, "_is_elyx_update", False):
                dl_path = os.path.join("/sdcard/Download", "re_extera_loader.elyx")
                with open(dl_path, "wb") as f:
                    f.write(plugin_bytes)
                self.plugin.log(f"Elyx update saved to {dl_path}")
                AndroidUtilities.runOnUIThread(UIRunnable(lambda: BulletinHelper.show_info("re:extera .elyx update downloaded to Downloads directory! Please install from file.", get_last_fragment())))
                return

            plugin_path = __file__
            if plugin_path.endswith(".pyc"):
                plugin_path = plugin_path[:-1]
                
            if plugin_path and os.path.exists(plugin_path):
                with open(plugin_path, "rb") as f:
                    old_bytes = f.read()
                if old_bytes != plugin_bytes:
                    with open(plugin_path, "wb") as f:
                        f.write(plugin_bytes)
                    self.plugin.log("Plugin updated successfully (requires restart)")
        except Exception as e:
            self.plugin.log(f"Failed to update plugin: {e}")

    def _load_from_local_path(self):
        local_dex_path = get_local_dex_path()
        if os.path.exists(local_dex_path):
            self.plugin.log(f"Local DEX found at {local_dex_path}")
            with open(local_dex_path, 'rb') as f:
                return f.read()
        return None

    def _load_from_cache(self):
        if os.path.exists(self.cache_file):
            with open(self.cache_file, 'rb') as f:
                return f.read()
        return None

    def load_and_start(self):
        self.plugin.log(f"Loading (channel: {self.channel})")

        local_bytes = self._load_from_local_path()
        if local_bytes is not None:
            try:
                self.start_from_bytes(local_bytes)
                self.plugin.log("Loaded from local storage")
                # Do not trigger auto-update checks when loaded from local file to prevent overriding local builds
                return
            except Exception as e:
                local_dex_path = get_local_dex_path()
                self.plugin.log(f"Local DEX failed ({e}), falling through to cache/download")
                try:
                    os.remove(local_dex_path)
                    self.plugin.log("Removed stale local DEX")
                except Exception:
                    pass

        cached_bytes = self._load_from_cache()
        if cached_bytes is not None:
            try:
                self.start_from_bytes(cached_bytes)
                self.plugin.log("Loaded from cache")
                try:
                    self._check_async_update()
                except Exception as e:
                    self.plugin.log(f"Update check failed: {e}")
            except Exception as e:
                self.plugin.log(f"Cached DEX failed ({e}), will download fresh")
        else:
            self.plugin.log("No cache found")

        if self.instance is None:
            self.plugin.log("Downloading fresh DEX...")
            try:
                remote_version, download_url = self._check_version()

                if remote_version is None:
                    return

                dex_bytes = self.download_and_cache(remote_version, download_url)
                self.start_from_bytes(dex_bytes)
                self.plugin.log("Loaded from fresh download")
            except Exception as e:
                err = str(e)
                if "proxy" in err:
                    return
                self.plugin.log(f"Fatal error: {e}")

    def _check_version(self, force=False):
        if self.channel == "dev":
            return self._check_dev_version(force)
        return self._check_release_version(force)

    def _check_async_update(self):
        def run_check():
            try:
                remote_version, download_url = self._check_version()
                if remote_version == "UNSUPPORTED_VERSION":
                    def show_warn():
                        BulletinHelper.show_info(_localize("no_official_update"), get_last_fragment())
                    AndroidUtilities.runOnUIThread(UIRunnable(show_warn))
                    return
                if remote_version is None:
                    return

                if self._needs_update(remote_version):
                    self.plugin.log("Update available, prompting user...")
                    self._prompt_update(remote_version, download_url)
            except Exception as e:
                self.plugin.log(f"Async update failed: {e}")

        threading.Thread(target=run_check).start()

    def _prompt_update(self, remote_version, download_url):
        cached = self.config.get_version(self.channel)
        
        def show_dialog(changelog_text):
            def do_update(*args):
                try:
                    if args and hasattr(args[0], 'dismiss'):
                        args[0].dismiss()
                except Exception:
                    pass
                BulletinHelper.show_info(_localize("downloading"), get_last_fragment())
                def run_download():
                    try:
                        self.download_and_cache(remote_version, download_url)
                        AndroidUtilities.runOnUIThread(UIRunnable(lambda: BulletinHelper.show_info(_localize("update_avail"), get_last_fragment())))
                    except Exception as e:
                        AndroidUtilities.runOnUIThread(UIRunnable(lambda: BulletinHelper.show_info(f"Update failed: {e}", get_last_fragment())))
                threading.Thread(target=run_download).start()

            def on_ui():
                context = get_last_fragment().getParentActivity()
                bld = AlertDialogBuilder(context)
                bld.set_title(f"re:extera has updated to version {remote_version}")
                bld.set_message(changelog_text)
                bld.set_positive_button("Update", do_update)
                bld.set_negative_button("Later", lambda *args: args[0].dismiss() if args else None)
                bld.show()
                
            AndroidUtilities.runOnUIThread(UIRunnable(on_ui))

        def fetch_changelog():
            try:
                if not cached or cached == "0":
                    show_dialog("No previous version found to compare.")
                    return
                
                base = str(cached)
                head = str(remote_version)
                
                if self.channel == "dev":
                    head_run = requests.get(f"https://api.github.com/repos/fossSquad/re-extera/actions/runs/{head}", headers={"User-Agent": USER_AGENT}).json()
                    base_run = requests.get(f"https://api.github.com/repos/fossSquad/re-extera/actions/runs/{base}", headers={"User-Agent": USER_AGENT}).json()
                    head = head_run.get("head_sha", head)
                    base = base_run.get("head_sha", base)
                
                if base == head:
                    show_dialog("No changes.")
                    return
                    
                compare_url = f"https://api.github.com/repos/fossSquad/re-extera/compare/{base}...{head}"
                r = requests.get(compare_url, headers={"User-Agent": USER_AGENT})
                r.raise_for_status()
                commits = r.json().get("commits", [])
                
                log_lines = []
                for c in commits:
                    msg = c["commit"]["message"].split("\n")[0]
                    author = c["author"]["login"] if c.get("author") else c["commit"]["author"]["name"]
                    log_lines.append(f"- {msg} ({author})")
                
                if not log_lines:
                    changelog_text = "No commits found in compare."
                else:
                    changelog_text = "\n".join(log_lines)
                show_dialog(changelog_text)
            except Exception as e:
                self.plugin.log(f"Failed to fetch changelog: {e}")
                show_dialog("Changelog unavailable.")
                
        threading.Thread(target=fetch_changelog).start()

    def check_updates_now(self):
        try:
            BulletinHelper.show_info(_localize("downloading"), get_last_fragment())
            def run_manual():
                try:
                    remote_version, download_url = self._check_version(force=True)
                    if remote_version == "UNSUPPORTED_VERSION":
                        def show_warn():
                            BulletinHelper.show_info(_localize("no_official_update"), get_last_fragment())
                        AndroidUtilities.runOnUIThread(UIRunnable(show_warn))
                        return
                    if remote_version is None:
                        err = self.config.data.get("last_error", "")
                        msg = f"Check failed: {err}" if err else "Failed to check updates"
                        def show_err():
                            BulletinHelper.show_info(msg, get_last_fragment())
                        AndroidUtilities.runOnUIThread(UIRunnable(show_err))
                        return

                    if self._needs_update(remote_version):
                        self.download_and_cache(remote_version, download_url)
                        def show_success():
                            BulletinHelper.show_info(_localize("update_avail"), get_last_fragment())
                        AndroidUtilities.runOnUIThread(UIRunnable(show_success))
                    else:
                        def show_uptodate():
                            BulletinHelper.show_info(_localize("up_to_date"), get_last_fragment())
                        AndroidUtilities.runOnUIThread(UIRunnable(show_uptodate))

                except Exception as e:
                    self.plugin.log(f"Manual update check failed: {e}")
                    err_str = str(e)
                    def show_exc():
                        BulletinHelper.show_info(f"Error: {err_str}", get_last_fragment())
                    AndroidUtilities.runOnUIThread(UIRunnable(show_exc))

            threading.Thread(target=run_manual).start()

        except Exception as e:
            self.plugin.log(f"Manual check start failed: {e}")
            BulletinHelper.show_info(f"Error: {e}", get_last_fragment())

    def get_version_display(self):
        try:
            target_class = getattr(self, "dex_main_class", None)
            if target_class is None:
                inst = self.getInstance()
                if inst is not None:
                    target_class = inst.getClass()
            if target_class is not None:
                v = target_class.getDeclaredField(VERSION_FIELD_NAME)
                v.setAccessible(True)
                ver = str(v.get(None))
                return f"v{ver}"
        except Exception as e:
            self.plugin.log(f"get_version_display error: {e}")
        
        cached = self.config.get_version(self.channel)
        if cached and str(cached) != "0":
            return f"cached:{cached}"
        return "not loaded"