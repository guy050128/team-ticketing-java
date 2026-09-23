from pathlib import Path
import shutil

config = Path('/etc/nginx/sites-available/czu-galgame')
backup = Path('/etc/nginx/sites-available/czu-galgame.before-ticketing-20260923')
source = config.read_text()
include = '    include /etc/nginx/snippets/ticketing-http.conf;\n'
if include not in source:
    needle = '    server_name _;\n'
    if source.count(needle) != 1:
        raise SystemExit('Unexpected Nginx config; no change made')
    if not backup.exists():
        shutil.copy2(config, backup)
    config.write_text(source.replace(needle, needle + include, 1))
print('Ticketing HTTP entry installed')
