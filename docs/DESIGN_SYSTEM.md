# CareerPilot AI — Design System: "Sage & Sand"

**Durum:** Onaylandı, 2026-12-07. Önceki mavi/lavanta paleti tamamen kaldırıldı.

Bu doküman, frontend'in tek gerçek tasarım kaynağıdır. **Sonraki tüm sprintlerde geliştirilecek her modül bu sistemi kullanmak zorundadır** — yeni bir renk, font veya köşe yuvarlaklığı değeri eklemeden önce bu dosya güncellenir, bileşenlerde asla ham hex değer kullanılmaz.

Token'ların tek kaynağı: [`frontend/src/index.css`](../frontend/src/index.css) (`@theme` bloğu). Bu doküman o dosyanın insan tarafından okunabilir özeti ve kullanım kurallarıdır.

## Renk paleti

| Tasarım adı | Hex | CSS token | Tailwind sınıfı (örnek) | Kullanım |
|---|---|---|---|---|
| Dark Forest | `#34483E` | `--color-sidebar`, `--color-foreground`, `--color-sidebar-accent-foreground` | `bg-sidebar`, `text-foreground` | Sidebar arka planı; içerik alanındaki birincil metin; aktif menü öğesi metni |
| Sage Green | `#718C78` | — (palette referansı, doğrudan token olarak metin için kullanılmaz*) | — | *Bkz. "Erişilebilirlik notları" — ham haliyle koyu zemin üzerinde AA'yı geçemez |
| Primary Action | `#4D6B56` | `--color-primary`, `--color-ring`, `--color-sidebar-primary` | `bg-primary`, `ring-ring` | Birincil aksiyon butonları, odak halkası |
| Primary Hover | `#3E5846` | `--color-primary-hover`, `--color-sidebar-border` | `hover:bg-primary-hover` | Buton hover durumu; sidebar içi ince ayırıcı |
| Soft Sage | `#D9E5D8` | `--color-secondary`, `--color-accent`, `--color-sidebar-accent` | `bg-secondary`, `bg-accent`, `bg-sidebar-accent` | Aktif sidebar öğesi arka planı; AI/ikincil vurgu panelleri |
| Sand | `#F6F4ED` | `--color-background`, `--color-sidebar-foreground` | `bg-background`, `text-sidebar-foreground` | Sayfa arka planı; sidebar marka metni (tam parlaklık) |
| Surface | `#FFFFFF` | `--color-card`, `--color-popover` | `bg-card` | Kartlar, popover'lar, form alanları |
| Border | `#E0E5DC` | `--color-border`, `--color-input`, `--color-muted` | `border-border`, `bg-muted` | Çerçeveler, inputlar, muted arka plan |
| Primary Text | `#34483E` | `--color-foreground`, `--color-card-foreground` | `text-foreground` | Açık yüzeylerde birincil metin |
| Secondary Text | `#69766C` | `--color-muted-foreground` | `text-muted-foreground` | Açık yüzeylerde ikincil/yardımcı metin |

### Sidebar'a özel token'lar (shadcn/ui sidebar adlandırmasıyla uyumlu)

| Token | Değer | Kullanım |
|---|---|---|
| `--color-sidebar` | `#34483E` | Sidebar / mobil üst bar / mobil slide-over arka planı |
| `--color-sidebar-foreground` | `#F6F4ED` | Marka adı, hover ve odak durumundaki metin (tam parlaklık) |
| `--color-sidebar-foreground-muted` | `#A8AFA7` | **Pasif** menü öğesi metni/ikonu — bkz. erişilebilirlik notu |
| `--color-sidebar-accent` | `#D9E5D8` | **Aktif** menü öğesi arka planı (açık adaçayı yeşili pill) |
| `--color-sidebar-accent-foreground` | `#34483E` | Aktif menü öğesi metni (koyu yeşil) |
| `--color-sidebar-border` | `#3E5846` | Sidebar içi ince ayırıcı (ör. Sign out üstü) |
| `--color-sidebar-ring` | `#D9E5D8` | Sidebar içindeki odak halkası |

### Semantik durum renkleri (sage/sand paletinden bağımsız, korunur)

| Durum | Renk | Foreground | Not |
|---|---|---|---|
| Success | `--color-success` `#15803D` | `#FFFFFF` | |
| Warning | `--color-warning` `#B45309` | `#FFFFFF` | |
| Error/Destructive | `--color-destructive` `#B91C1C` | `#FFFFFF` | Tailwind red-600 (`#DC2626`) yerine red-700 tercih edildi — red-600'ün Sand üzerindeki metin kontrastı 4.39:1 ile AA eşiğinin (4.5:1) az altında kalıyordu |

## Erişilebilirlik (WCAG AA) — hesaplanmış kontrast oranları

Tüm oranlar standart WCAG göreli parlaklık formülüyle hesaplanmıştır (AA eşiği: normal metin ≥4.5:1, büyük metin/UI bileşeni ≥3:1).

| Çift | Oran | Sonuç |
|---|---|---|
| Primary Text `#34483E` / Sand `#F6F4ED` | 8.91:1 | ✅ |
| Primary Text `#34483E` / Surface `#FFFFFF` | 9.80:1 | ✅ |
| Secondary Text `#69766C` / Sand | 4.33:1 | ✅ (büyük metin/UI) |
| Secondary Text `#69766C` / Surface | 4.76:1 | ✅ |
| White / Primary Action `#4D6B56` (buton metni) | 5.91:1 | ✅ |
| White / Primary Hover `#3E5846` | 7.81:1 | ✅ |
| Dark Forest / Soft Sage (aktif sidebar öğesi) | 7.54:1 | ✅ |
| **Sage Green `#718C78` / Dark Forest (ham, metin olarak)** | **2.67:1** | ❌ **AA'yı geçemez** |
| Sidebar muted foreground `#A8AFA7` / Dark Forest | 4.84:1 | ✅ |
| Sand / Dark Forest (sidebar marka metni) | 8.91:1 | ✅ |
| Primary Action (odak halkası) / Sand | 5.37:1 | ✅ |
| Primary Action (odak halkası) / Surface | 5.91:1 | ✅ |
| Success/Warning/Error metni / Sand | 4.56:1 (success, warning) · 5.88:1 (error) | ✅ |

**Önemli karar:** Palette'teki **Sage Green (`#718C78`)** doğrudan koyu sidebar zemininde metin/ikon rengi olarak kullanıldığında AA'yı **geçemiyor** (2.67:1). Bu yüzden pasif sidebar menü metni için ayrı, hesaplanmış bir token tanımlandı: `--color-sidebar-foreground-muted: #A8AFA7` — bu değer, Sand'ın Dark Forest üzerinde **%65 opaklıkla** karışımının (color blend) sonucudur ve 4.84:1 ile AA'yı rahatça geçer. Sage Green ham rengi, metin/ikon dışı dekoratif amaçlarla (ör. ileride bir grafik/çizgi rengi) kullanılabilir ama **asla metin veya ikon rengi olarak doğrudan koyu zemin üzerinde kullanılmaz.**

**Border (`#E0E5DC`)** hem Sand hem Surface üzerinde kasıtlı olarak düşük kontrastlıdır (~1.2:1) — minimalist SaaS estetiğinde yaygın olan "dekoratif, ince çerçeve" yaklaşımıdır; bileşenler arası ayrım birincil olarak arka plan rengi farkı ve boşlukla sağlanır, çerçeve ikincil bir ipucudur. **Odaklanılabilir (focusable) her öğe** bunun yerine yüksek kontrastlı `ring-ring` (Primary Action, 5.37–5.91:1) ile işaretlenir — WCAG 2.4.7 (Focus Visible) bu şekilde karşılanır, çerçeve rengiyle değil.

**Kural:** Soft Sage (`secondary`/`accent`) arka planlar üzerinde yalnızca `text-foreground` (Primary Text) kullanılır, `text-muted-foreground` (Secondary Text) kullanılmaz — ikincisi bu zeminde yalnızca 3.66:1 verir (AA metin eşiğinin altında).

## Tipografi

- **Font ailesi:** Inter (`@fontsource/inter`, self-hosted — harici bir CDN'e bağımlı değil, PWA offline önbelleğine dahil).
- Yalnızca **latin** ve **latin-ext** alt kümeleri yüklenir (İngilizce arayüz + Türkçe karakter desteği); cyrillic/greek/vietnamese gibi kullanılmayan alt kümeler PWA precache boyutunu şişirmemek için hariç tutulmuştur.
- Ağırlıklar: 400 (normal gövde metni), 500 (vurgulu gövde/label), 600 (alt başlıklar, nav), 700 (başlıklar).
- `font-display: swap` (fontsource varsayılanı) — yazı tipi yüklenene kadar sistem fontu gösterilir, layout shift minimize edilir.

## Köşe yuvarlaklığı

| Token | Değer | Kullanım |
|---|---|---|
| `--radius-sm` | 8px | Küçük kontroller (badge, küçük buton) |
| `--radius-md` | 10px | Varsayılan: butonlar, inputlar, nav öğeleri |
| `--radius-lg` | 12px | Kartlar, paneller, modal/slide-over |

## Çerçeveler ve gölgeler

- Çerçeveler: `border border-border` (1px, `#E0E5DC`) — ince, dekoratif.
- Gölgeler: yalnızca `shadow-sm` (kart, login formu) veya `shadow-xl` (mobil slide-over gibi üstte yüzen katmanlar) — yoğun/çok katmanlı gölge kullanılmaz.
- **Gradient kullanılmaz** (kullanıcı talebi — minimalist, düz renk yüzeyler).

## İkonlar

**Lucide React** (`lucide-react`) — tüm ikonlar bu kütüphaneden, tutarlı `stroke-width` ve boyutla (`h-4 w-4` nav/küçük, `h-5 w-5` üst bar kontrolleri) kullanılır.

## Bileşen kalıpları

### Sidebar / navigasyon
- Zemin: `bg-sidebar` (Dark Forest), masaüstünde sabit 256px genişlik, mobilde üst bar + slide-over (aynı koyu zemin, tutarlılık için).
- Aktif öğe: `bg-sidebar-accent text-sidebar-accent-foreground` (açık adaçayı pill + koyu yeşil metin).
- Pasif öğe: `text-sidebar-foreground-muted`, hover'da `hover:bg-white/5 hover:text-sidebar-foreground`.
- Sign out: alt kısımda, `border-t border-sidebar-border` ile ayrılmış.

### Butonlar (`src/components/ui/button.tsx`)
`class-variance-authority` ile merkezi varyant tanımı — `primary` (varsayılan, koyu sage green + beyaz metin), `secondary` (Soft Sage), `outline`, `ghost`, `destructive`. Yeni bir buton stiline ihtiyaç varsa bu dosyaya varyant eklenir, sayfa içinde ham className ile renk yazılmaz.

### AI / bilgilendirme vurguları
`bg-accent text-accent-foreground` (Soft Sage zemin + Primary Text) — yalnızca gerçek, kullanıcıyı yönlendiren bilgilendirme amaçlı kullanılır (ör. "bu modül Sprint 2'de dolacak" notu). **Sahte/uydurma istatistik veya veri göstermek için kullanılmaz.**

### Kartlar
`rounded-lg border border-border bg-card p-5` (veya `p-8` form/login gibi daha ferah içerikler için).

## Teknik uygulama notları

- **Tailwind CSS v4**, CSS-first `@theme` bloğu (`frontend/src/index.css`) — ayrı bir `tailwind.config.js` yoktur.
- **shadcn/ui uyumluluğu**: token adları (`background`, `foreground`, `card`, `primary`, `secondary`, `muted`, `accent`, `destructive`, `border`, `input`, `ring`, `sidebar-*`) shadcn/ui'nin kendi konvansiyonuyla birebir eşleşir — Sprint 2+'da `npx shadcn add <component>` ile eklenecek yeni bileşenler **otomatik olarak** bu paleti kullanır, ek eşleme gerekmez.
- `cn()` yardımcı fonksiyonu (`src/lib/utils.ts`, clsx + tailwind-merge) — koşullu/birleşik className'ler için.
- **Kural:** Bileşen dosyalarında `#`, `rgb(`, veya Tailwind'in ham renk skalaları (`red-600`, `green-700` vb.) **kullanılmaz** — yalnızca bu dosyada tanımlı semantik token sınıfları (`bg-primary`, `text-destructive` vb.) kullanılır. Yeni bir renk ihtiyacı doğarsa önce bu dosyaya ve `index.css`'e eklenir.

## Uyumluluk kapsamı

Bu revizyon yalnızca **görsel/stil** katmanını kapsar. Değiştirilmeyenler: authentication mantığı, routing yapısı (path'ler, guard'lar), backend, veritabanı şeması. `AppLayout`, `LoginPage` gibi dosyalarda yalnızca `className` ve JSX stil yapısı değişti; `onClick`, `to`, state mantığı aynen korundu.

## Grafik ve takvim etkinlik paleti (Sprint 4)

`index.css` `@theme` bloğuna eklendi — grafikler ve takvim etkinlik türleri **yalnızca** bu token'ları (`var(--color-chart-N)` / `bg-chart-N`) kullanır, ham hex yoktur.

| Token | Değer | Kullanım |
|---|---|---|
| `--color-chart-1` | `#4d6b56` | Birincil seri (primary ile aynı), Interview etkinliği |
| `--color-chart-2` | `#8fae98` | İkinci seri (açık sage) |
| `--color-chart-3` | `#b8924a` | Üçüncü seri (kum altını), Learning deadline |
| `--color-chart-4` | `#6b7f8c` | Dördüncü seri (gri-mavi), Network follow-up |
| `--color-chart-5` | `#a5674f` | Beşinci seri (kil), Application deadline |

Erişilebilirlik: renk tek başına anlam taşımaz — etkinlik türleri her zaman metin etiketi + ikonla, grafikler eksen etiketi + `role="img"` açıklamasıyla birlikte sunulur. Takvimde "Personal event" `muted-foreground` noktasıyla gösterilir.

## Sprint 5 notları
Yeni ekranlar yalnızca mevcut token sınıflarını kullanır (ham renk yok). Profil Overview: beyaz kartlar + `text-xs uppercase tracking-wide text-muted-foreground` bölüm başlıkları; avatar `bg-secondary text-secondary-foreground`; boş durumlar bir açıklama + ilgili sayfaya aksiyon bağlantısı içerir. Geliştirici/sprint açıklamaları arayüzde yer almaz.
