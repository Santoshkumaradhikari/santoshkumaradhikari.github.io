const assert = require("node:assert/strict");
const fs = require("node:fs");
const vm = require("node:vm");

for (const path of [
  "browser-app/app/assets/ui/panel.html",
  "browser-app/gecko-preview/app/src/main/assets/ui/panel.html",
]) {
  const source = fs.readFileSync(path, "utf8");
  const start = source.indexOf("function paintList(which)");
  const stop = source.indexOf("const ENGINES", start);
  assert(start >= 0 && stop > start);
  const state = { clearHist: {}, listTitle: {}, listBox: {
    insertAdjacentHTML(where, value) {
      assert.equal(where, "afterbegin");
      this.innerHTML = value + this.innerHTML;
    }
  }};
  const vmContext = vm.createContext({
    $: id => state[id],
    NB: { history: () => "[]", offline: () => "[]", bookmarks: () => "[]" },
    esc: x => x,
  });
  vm.runInContext(source.slice(start, stop), vmContext);
  vm.runInContext('paintList("bookmarks")', vmContext);
  assert.match(state.listBox.innerHTML, /data-act="bookmarkimport">/);
  assert.match(state.listBox.innerHTML, /data-act="bookmarkexport" disabled>/);
  vmContext.NB.bookmarks = () => '[{"title":"News","url":"https://example.org/"}]';
  vm.runInContext('paintList("bookmarks")', vmContext);
  assert.match(state.listBox.innerHTML, /data-act="bookmarkexport">/);
  for (const screen of ["history", "offlinepages"]) {
    vm.runInContext(`paintList("${screen}")`, vmContext);
    assert.doesNotMatch(state.listBox.innerHTML, /bookmark(?:import|export)/);
  }
}
console.log("Bookmark panel checks passed for both editions: 10");
