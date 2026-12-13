function compile(read) {
  const java = read('src/np/com/santoshkumaradhikari/browser/Shields.java')
  const media = read('app/assets/media.js')
  const unique = arr => [...new Set(arr)].sort()
  const domains = unique(read('app/assets/blocklist.txt').split(/\r?\n/).map(x=>x.trim()).filter(x=>x&&!x.startsWith('#')))
  if (domains.some(d=>!/^([a-z0-9-]+\.)+[a-z0-9-]+$/.test(d))) throw Error('Invalid domain')
  function selectors(raw) {
    const items = unique(raw.split(','))
    if(items.some(x=>!/^[A-Za-z0-9_ .#\[\]'"=^*():>\-]+$/.test(x)||x.includes('##'))) throw Error('Unsafe selector')
    return items
  }
  function css(name) {
    const raw = java.split('String '+name+' = ')[1].split('{display:none!important}')[0]
    return selectors([...raw.matchAll(/"([^"]*)"/g)].map(m=>m[1]).join(''))
  }
  const paths = [...java.split('static boolean adPath')[1].split('static boolean trackerMatch')[0].matchAll(/path\.endsWith\("([/a-z0-9.-]+)"\)/g)].map(m=>m[1])
  const cards = media.split("style('__nbAdCards',enabled ?")[1].split('{display:none!important}')[0]+"'"
  const groups = media.split("style('__nbAdGroups',enabled ?")[1].split('@supports selector(:has(*)){')[1].split('{display:none!important}')[0]
  const yt = selectors([...cards.matchAll(/'([^']*)'/g)].map(m=>m[1]).join('')+','+groups)
  const generic = css('CSS')
  const catalog = [...java.split('LISTS = {')[1].split('};')[0].matchAll(/^\s*\{(".*")\},?$/gm)].map(m=>JSON.parse('['+m[1]+']'))
  const counts = [domains.length,paths.length,generic.length,yt.length,catalog.length]
  if(counts.join() !== '282,10,30,47,31') throw Error('Review source changes '+counts)
  const lines = ['! Title: Nepal Browser 2.0 local protection', ...domains.map(x=>'||'+x+'^$third-party')]
  for(const path of paths) {
    const re = new RegExp('^https?://[^/?#]+[^?#]*'+path.replaceAll('.','\\.')+'/?([?#]|$)')
    if(!re.test('https://example.org/foo'+path+'/?x')||re.test('https://example.org/?q='+path)||re.test('https://example.org'+path+'x')) throw Error(path)
    lines.push('/'+re.source+'/$third-party,match-case')
  }
  lines.push(...generic.map(x=>'##'+x), ...yt.map(x=>'youtube.com,youtube-nocookie.com##'+x))
  return {'nepal-filters.txt':lines.join('\n')+'\n',
          'optional-cookie-filters.txt':css('COOKIE_CSS').map(x=>'##'+x+'\n').join(''),
          'sources.json':JSON.stringify(catalog,null,2)+'\n'}
}

const fs = require('node:fs')
const path = require('node:path')
const output = compile(file=>fs.readFileSync(path.join(__dirname,'..',file),'utf8'))
for(const [name,content] of Object.entries(output)){
  const dest = path.join(__dirname,name)
  if(process.argv[2]==='--write') fs.writeFileSync(dest,content)
  else if(fs.readFileSync(dest,'utf8')!==content) throw Error('Stale '+name)
  console.log(name,content.trim().split('\n').length,'lines')
}
