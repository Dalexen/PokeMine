// Written by tools/release.py
const RELEASE = "1.0.0";
const FILES = {
  "26.4.1": "pokemine-1.0.0+mc26.4-26.4.1.jar",
  "26.4": "pokemine-1.0.0+mc26.4-26.4.1.jar",
  "26.3": "pokemine-1.0.0+mc26.3.jar",
  "26.2": "pokemine-1.0.0+mc26.2.jar",
  "26.1.2": "pokemine-1.0.0+mc26.1-26.1.2.jar",
  "26.1.1": "pokemine-1.0.0+mc26.1-26.1.2.jar",
  "26.1": "pokemine-1.0.0+mc26.1-26.1.2.jar",
  "1.21.11": "pokemine-1.0.0+mc1.21.11.jar",
  "1.21.10": "pokemine-1.0.0+mc1.21.9-1.21.10.jar",
  "1.21.9": "pokemine-1.0.0+mc1.21.9-1.21.10.jar",
  "1.21.8": "pokemine-1.0.0+mc1.21.6-1.21.8.jar",
  "1.21.7": "pokemine-1.0.0+mc1.21.6-1.21.8.jar",
  "1.21.6": "pokemine-1.0.0+mc1.21.6-1.21.8.jar",
  "1.21.5": "pokemine-1.0.0+mc1.21.5.jar",
  "1.21.4": "pokemine-1.0.0+mc1.21.2-1.21.4.jar",
  "1.21.3": "pokemine-1.0.0+mc1.21.2-1.21.4.jar",
  "1.21.2": "pokemine-1.0.0+mc1.21.2-1.21.4.jar",
  "1.21.1": "pokemine-1.0.0+mc1.21-1.21.1.jar",
  "1.21": "pokemine-1.0.0+mc1.21-1.21.1.jar",
  "1.20.6": "pokemine-1.0.0+mc1.20.5-1.20.6.jar",
  "1.20.5": "pokemine-1.0.0+mc1.20.5-1.20.6.jar",
  "1.20.4": "pokemine-1.0.0+mc1.20.2-1.20.4.jar",
  "1.20.3": "pokemine-1.0.0+mc1.20.2-1.20.4.jar",
  "1.20.2": "pokemine-1.0.0+mc1.20.2-1.20.4.jar",
  "1.20.1": "pokemine-1.0.0+mc1.20-1.20.1.jar",
  "1.20": "pokemine-1.0.0+mc1.20-1.20.1.jar"
};
const version = document.getElementById("version"), download = document.getElementById("download");
for (const name of Object.keys(FILES)) version.add(new Option(name, name));
function pick() {
  download.href = `https://github.com/Dalexen/PokeMine/releases/download/${RELEASE}/${encodeURIComponent(FILES[version.value])}`;
}
version.addEventListener("change", pick);
pick();
