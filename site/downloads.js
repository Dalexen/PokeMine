const RELEASE = "1.0.0";
const FILES = {"26.4.1": "pokemine-1.0.0+mc26.4.1.jar", "1.20.1": "x.jar"};
const version = document.getElementById("version"), download = document.getElementById("download");
for (const name of Object.keys(FILES)) version.add(new Option(name, name));
function pick() { download.href = `https://github.com/Dalexen/PokeMine/releases/download/${RELEASE}/${encodeURIComponent(FILES[version.value])}`; }
version.addEventListener("change", pick);
pick();
