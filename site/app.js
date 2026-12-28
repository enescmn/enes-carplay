{
  const repo = document.documentElement.dataset.repo;
  const byId = id => document.getElementById(id);
  const date = value => new Date(value).toLocaleDateString('tr-TR', { day: 'numeric', month: 'long', year: 'numeric' });
  const apkOf = release => release.assets.find(asset => asset.name === 'EnesCarPlay.apk');

  const show = releases => {
    const published = releases.filter(release => !release.draft && !release.prerelease && apkOf(release));
    if (!published.length) throw new Error('no release');
    const apk = apkOf(published[0]);
    byId('version').textContent = `${published[0].tag_name}, ${date(published[0].published_at)}, ${(apk.size / 1048576).toFixed(1)} MB`;
    byId('hash').textContent = (apk.digest || '').replace('sha256:', '') || 'Sürüm sayfasındaki SHA256SUMS.txt dosyasına bak.';
    byId('history').replaceChildren(...published.map(release => {
      const item = document.createElement('li');
      const link = document.createElement('a');
      link.href = release.html_url;
      link.textContent = release.tag_name;
      item.append(link, ` ${date(release.published_at)}`);
      return item;
    }));
  };

  fetch(`https://api.github.com/repos/${repo}/releases?per_page=20`)
    .then(response => { if (!response.ok) throw new Error(response.status); return response.json(); })
    .then(show)
    .catch(() => {
      byId('version').textContent = 'Sürüm bilgisi şu an alınamadı. İndirme düğmesi yine son sürümü verir.';
      byId('hash').textContent = 'Sürüm sayfasındaki SHA256SUMS.txt dosyasına bak.';
    });
}
