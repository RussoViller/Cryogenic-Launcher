"""O relógio dos eventos da Hyoka. Roda no GitHub Actions (.github/workflows/hyoka_events.yml).

A chave de cada evento (<id>.key) fica nos arquivos da release "hyoka-events" só enquanto ele está aberto. O Launcher precisa dela para
abrir a skin: quando este programa apaga a chave, o código para de funcionar para todo mundo, não importa a data do celular nem se o APK
foi modificado. Arquivo de release apagado não fica em histórico nenhum (por isso a chave nunca vai para dentro do repositório).
"""
import datetime
import email.utils
import json
import os
import sys
import time
import urllib.error
import urllib.request

API = os.environ.get("GITHUB_API_URL", "https://api.github.com") + "/repos/" + os.environ["GITHUB_REPOSITORY"]
TOKEN = os.environ["GITHUB_TOKEN"]
# começou pouco antes do fim: espera a hora certa em vez de deixar para a próxima vez (o GitHub às vezes atrasa)
WAIT = 25 * 60
# num repositório parado por 60 dias o GitHub desliga os horários: uma marca de vez em quando mantém tudo ligado
PULSE = 20 * 86400


def call(method, path):
    """Volta (resposta, hora do servidor do GitHub). (None, hora) = não existe."""
    request = urllib.request.Request(API + path, method=method)
    request.add_header("Authorization", "Bearer " + TOKEN)
    request.add_header("Accept", "application/vnd.github+json")
    for again in range(5):
        try:
            with urllib.request.urlopen(request, timeout=30) as r:
                text = r.read()
                return (json.loads(text) if text else None), server_time(r.headers)
        except urllib.error.HTTPError as e:
            if e.code == 404:
                return None, server_time(e.headers)
            if e.code < 500 or again == 4:
                raise
        except urllib.error.URLError:
            if again == 4:
                raise
        time.sleep(3 * (again + 1))


def server_time(headers):
    return email.utils.parsedate_to_datetime(headers["Date"]).timestamp()


def moment(text):
    return datetime.datetime.fromisoformat(text.replace("Z", "+00:00")).timestamp()


def stamp(at):
    return datetime.datetime.fromtimestamp(at, datetime.timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ")


def left(seconds):
    minutes = int(seconds // 60)
    return f"{minutes // 1440} d {minutes // 60 % 24} h {minutes % 60} min"


def keys(tag, name):
    """Os arquivos com a chave que ainda estão na release, e a hora."""
    release, now = call("GET", f"/releases/tags/{tag}")
    if release is None:
        return None, now
    files, now = call("GET", f"/releases/{release['id']}/assets?per_page=100")
    return [f for f in files if f["name"] == name], now


def main(path):
    with open(path, encoding="utf-8") as f:
        text = f.read()
    book = json.loads(text)
    tag = book.get("release", "hyoka-events")
    lines = []
    stuck = []
    for event in book["events"]:
        name = event["id"] + ".key"
        ends = moment(event["ends"])
        here, now = keys(tag, name)
        if event["open"] and 0 < ends - now <= WAIT:
            print(f"{event['name']}: acaba em {int(ends - now)} s, esperando a hora certa", flush=True)
            time.sleep(ends - now)
            here, now = keys(tag, name)
        if now >= ends or not event["open"]:
            for f in here or []:
                call("DELETE", f"/releases/assets/{f['id']}")
                print(f"{event['name']}: chave apagada em {stamp(now)}", flush=True)
            if here and keys(tag, name)[0]:
                stuck.append(f"{event['name']}: a chave ainda está na release")
            if event["open"]:
                event["open"] = False
                event["closed"] = stamp(now)
            lines.append(f"- **{event['name']}**: encerrado")
        elif here:
            lines.append(f"- **{event['name']}**: aberto, faltam **{left(ends - now)}**")
        else:
            lines.append(f"- **{event['name']}**: faltam {left(ends - now)}, mas `{name}` ainda não está na release `{tag}`")
            print(f"::warning::{name} ainda não está na release {tag}: o código do evento não abre nada")
    print("\n".join(lines))
    if os.environ.get("GITHUB_STEP_SUMMARY"):
        with open(os.environ["GITHUB_STEP_SUMMARY"], "a", encoding="utf-8") as f:
            f.write(f"## Eventos da Hyoka\n\n{stamp(now)}\n\n" + "\n".join(lines) + "\n")
    if now - moment(book.get("checked", "1970-01-01T00:00:00Z")) > PULSE:
        book["checked"] = stamp(now)
    new = json.dumps(book, ensure_ascii=False, indent=2) + "\n"
    if new != text:
        with open(path, "w", encoding="utf-8") as f:
            f.write(new)
    if stuck:
        sys.exit("\n".join(stuck))


if __name__ == "__main__":
    main(sys.argv[1])
