# Archwood blossom texture provenance

Codex generated the ten originals with its built-in `image_gen.imagegen` tool on 2026-12-19 UTC, using one call per tile and requesting a transparent background in each call. The tool did not expose a model identifier.

The `originals/` directory contains byte-for-byte copies of the generated PNGs. Each export uses the entire corresponding original, point-sampled to 16 × 16 with GraphicsMagick (`-filter point -resize 16x16!`) and saved as an 8-bit RGBA PNG. The alpha handling for each tile is listed below. RGB values come from the sampled source pixels.

| Tile | Source dimensions | Alpha handling |
| --- | --- | --- |
| `green_sparse.png` | 1254 × 1254 | The generated cutouts contained a baked-in checkerboard. Set alpha to 0 where all RGB channels are at least 195 and their range is at most 12. Set other pixels to alpha 255. |
| `green_full.png` | 1254 × 1254 | Cleared the gray checker pattern in partially transparent cutouts by setting sampled alpha below 192 to 0. Retained all other alpha values. |
| `red_sparse.png` | 1254 × 1254 | Preserved the sampled source alpha. |
| `red_full.png` | 1254 × 1254 | Preserved the sampled source alpha. |
| `yellow_sparse.png` | 1254 × 1254 | Preserved the sampled source alpha. |
| `yellow_full.png` | 1254 × 1254 | Preserved the sampled source alpha. |
| `blue_sparse.png` | 1254 × 1254 | Set sampled alpha values of 1–3 to 0 to clear the cutouts. Retained all other alpha values. |
| `blue_full.png` | 1254 × 1254 | Preserved the sampled source alpha. |
| `purple_sparse.png` | 1254 × 1254 | Cleared the gray checker pattern in partially transparent cutouts by setting sampled alpha below 192 to 0. Retained all other alpha values. |
| `purple_full.png` | 1254 × 1254 | Preserved the sampled source alpha. |

## Exact generation prompts

### green_sparse

- Original copy `originals/green_sparse.png`
- Tool output `01a28d6a-bc69-75d3-9cf9-a1205c7bb2d6/exec-54be0fb5-08d4-41d7-aa06-30dbcf64c65a.png`
- Original SHA-256 `81174d209d2b28b4acb1c9b99f60969a25b6c79c5336ca53174a34ed93f4b603`

Create one original Minecraft mod block-face texture for a blooming Archwood tree. This is an edge-to-edge square canopy texture, a flat close-up field of overlapping tiny clusters of leaves with blossoms growing among them. Match the visual density of a classic 16 by 16 pixel voxel foliage block. Build the picture on a strict 16 by 16 logical grid enlarged at integer scale across the entire square canvas. Use large flat hard-edged square pixels and a limited hand-pixel-art palette. The picture will be nearest-neighbor sampled down to just 16 by 16 pixels; each blossom should read in only 3 to 5 logical pixels. Scatter a few small genuinely transparent cutout holes between leaves across the texture (roughly 10 to 18 percent of the canvas, actual PNG alpha), with leafy material reaching all four edges and corners so it tiles as a cubical canopy. Use clustered highlights and dark shadows in the foliage. Show only one texture covering the square, flush to the canvas boundary with no padding, border, lettering, checkerboard, smooth gradients, perspective, branch, isolated bouquet, or big central flower. Deep woodland green and luminous emerald leaves with ivory petals and warm gold flower centers. Sparse bloom: show only 2 or 3 tiny, widely spaced blossoms, with foliage clearly dominating.

### green_full

- Original copy `originals/green_full.png`
- Tool output `01a28d6a-bc69-75d3-9cf9-a1205c7bb2d6/exec-3b4835fb-5578-4519-91de-5c18e4603f2c.png`
- Original SHA-256 `ca16b39d5cd5103e7ab760e4813be588c855e9c3297f2add1a6be6b979b7007f`

Create one original Minecraft mod block-face texture for a blooming Archwood tree. This is an edge-to-edge square canopy texture, a flat close-up field of overlapping tiny clusters of leaves with blossoms growing among them. Match the visual density of a classic 16 by 16 pixel voxel foliage block. Build the picture on a strict 16 by 16 logical grid enlarged at integer scale across the entire square canvas. Use large flat hard-edged square pixels and a limited hand-pixel-art palette. The picture will be nearest-neighbor sampled down to just 16 by 16 pixels; each blossom should read in only 3 to 5 logical pixels. Scatter a few small genuinely transparent cutout holes between leaves across the texture (roughly 10 to 18 percent of the canvas, actual PNG alpha), with leafy material reaching all four edges and corners so it tiles as a cubical canopy. Use clustered highlights and dark shadows in the foliage. Show only one texture covering the square, flush to the canvas boundary with no padding, border, lettering, checkerboard, smooth gradients, perspective, branch, isolated bouquet, or big central flower. Deep woodland green and luminous emerald leaves with ivory petals and warm gold flower centers. Full bloom: show about 7 to 9 small, scattered blossoms across the entire tile including near its edges, comfortably intermixed with visible foliage.

### red_sparse

- Original copy `originals/red_sparse.png`
- Tool output `01a28d6a-bc69-75d3-9cf9-a1205c7bb2d6/exec-b2f2efc3-a6cb-4daf-b227-d1308d7f784e.png`
- Original SHA-256 `8f840b6812d5f7f78c7dde5676e49d4cf87132075e32414fd08d6e579ba19b78`

Create one original Minecraft mod block-face texture for a blooming Archwood tree. This is an edge-to-edge square canopy texture, a flat close-up field of overlapping tiny clusters of leaves with blossoms growing among them. Match the visual density of a classic 16 by 16 pixel voxel foliage block. Build the picture on a strict 16 by 16 logical grid enlarged at integer scale across the entire square canvas. Use large flat hard-edged square pixels and a limited hand-pixel-art palette. The picture will be nearest-neighbor sampled down to just 16 by 16 pixels; each blossom should read in only 3 to 5 logical pixels. Scatter a few small genuinely transparent cutout holes between leaves across the texture (roughly 10 to 18 percent of the canvas, actual PNG alpha), with leafy material reaching all four edges and corners so it tiles as a cubical canopy. Use clustered highlights and dark shadows in the foliage. Show only one texture covering the square, flush to the canvas boundary with no padding, border, lettering, checkerboard, smooth gradients, perspective, branch, isolated bouquet, or big central flower. Dark garnet and scarlet leaves with vivid orange and amber flame-shaped flowers. Sparse bloom: show only 2 or 3 tiny, widely spaced blossoms, with foliage clearly dominating.

### red_full

- Original copy `originals/red_full.png`
- Tool output `01a28d6a-bc69-75d3-9cf9-a1205c7bb2d6/exec-5dde3688-1456-40d3-af05-162eaa1b5cc0.png`
- Original SHA-256 `4f37adff4edf4a3768c25de29eab8fc840bfea02041e6db017b3c16f1ec94ad6`

Create one original Minecraft mod block-face texture for a blooming Archwood tree. This is an edge-to-edge square canopy texture, a flat close-up field of overlapping tiny clusters of leaves with blossoms growing among them. Match the visual density of a classic 16 by 16 pixel voxel foliage block. Build the picture on a strict 16 by 16 logical grid enlarged at integer scale across the entire square canvas. Use large flat hard-edged square pixels and a limited hand-pixel-art palette. The picture will be nearest-neighbor sampled down to just 16 by 16 pixels; each blossom should read in only 3 to 5 logical pixels. Scatter a few small genuinely transparent cutout holes between leaves across the texture (roughly 10 to 18 percent of the canvas, actual PNG alpha), with leafy material reaching all four edges and corners so it tiles as a cubical canopy. Use clustered highlights and dark shadows in the foliage. Show only one texture covering the square, flush to the canvas boundary with no padding, border, lettering, checkerboard, smooth gradients, perspective, branch, isolated bouquet, or big central flower. Dark garnet and scarlet leaves with vivid orange and amber flame-shaped flowers. Full bloom: show about 7 to 9 small, scattered blossoms across the entire tile including near its edges, comfortably intermixed with visible foliage.

### yellow_sparse

- Original copy `originals/yellow_sparse.png`
- Tool output `01a28d6a-bc69-75d3-9cf9-a1205c7bb2d6/exec-3b6cb65d-52c4-489e-a0e4-33e9a129a29f.png`
- Original SHA-256 `7caa037abf7c31266951f2593337bf8c8f76b2af791dce62e2e6430611cae88e`

Create one original Minecraft mod block-face texture for a blooming Archwood tree. This is an edge-to-edge square canopy texture, a flat close-up field of overlapping tiny clusters of leaves with blossoms growing among them. Match the visual density of a classic 16 by 16 pixel voxel foliage block. Build the picture on a strict 16 by 16 logical grid enlarged at integer scale across the entire square canvas. Use large flat hard-edged square pixels and a limited hand-pixel-art palette. The picture will be nearest-neighbor sampled down to just 16 by 16 pixels; each blossom should read in only 3 to 5 logical pixels. Scatter a few small genuinely transparent cutout holes between leaves across the texture (roughly 10 to 18 percent of the canvas, actual PNG alpha), with leafy material reaching all four edges and corners so it tiles as a cubical canopy. Use clustered highlights and dark shadows in the foliage. Show only one texture covering the square, flush to the canvas boundary with no padding, border, lettering, checkerboard, smooth gradients, perspective, branch, isolated bouquet, or big central flower. Ochre and golden-yellow leaves with luminous pale-gold starburst petals and brighter cream-gold centers. Sparse bloom: show only 2 or 3 tiny, widely spaced blossoms, with foliage clearly dominating.

### yellow_full

- Original copy `originals/yellow_full.png`
- Tool output `01a28d6a-bc69-75d3-9cf9-a1205c7bb2d6/exec-24badb3a-5ee6-4b50-9055-2ae18a10f163.png`
- Original SHA-256 `e5f7d53c3f057f0492d4a370c17b703689a5eb4b583910adf65c813603008809`

Create one original Minecraft mod block-face texture for a blooming Archwood tree. This is an edge-to-edge square canopy texture, a flat close-up field of overlapping tiny clusters of leaves with blossoms growing among them. Match the visual density of a classic 16 by 16 pixel voxel foliage block. Build the picture on a strict 16 by 16 logical grid enlarged at integer scale across the entire square canvas. Use large flat hard-edged square pixels and a limited hand-pixel-art palette. The picture will be nearest-neighbor sampled down to just 16 by 16 pixels; each blossom should read in only 3 to 5 logical pixels. Scatter a few small genuinely transparent cutout holes between leaves across the texture (roughly 10 to 18 percent of the canvas, actual PNG alpha), with leafy material reaching all four edges and corners so it tiles as a cubical canopy. Use clustered highlights and dark shadows in the foliage. Show only one texture covering the square, flush to the canvas boundary with no padding, border, lettering, checkerboard, smooth gradients, perspective, branch, isolated bouquet, or big central flower. Ochre and golden-yellow leaves with luminous pale-gold starburst petals and brighter cream-gold centers. Full bloom: show about 7 to 9 small, scattered blossoms across the entire tile including near its edges, comfortably intermixed with visible foliage.

### blue_sparse

- Original copy `originals/blue_sparse.png`
- Tool output `01a28d6a-bc69-75d3-9cf9-a1205c7bb2d6/exec-9bcf7615-fcc8-42b5-8eec-6355091ad3a9.png`
- Original SHA-256 `7cd10cab77cdfb2f0f760bbe677018afbae251db41bafb6c3cf1f691d9af2dcc`

Create one original Minecraft mod block-face texture for a blooming Archwood tree. This is an edge-to-edge square canopy texture, a flat close-up field of overlapping tiny clusters of leaves with blossoms growing among them. Match the visual density of a classic 16 by 16 pixel voxel foliage block. Build the picture on a strict 16 by 16 logical grid enlarged at integer scale across the entire square canvas. Use large flat hard-edged square pixels and a limited hand-pixel-art palette. The picture will be nearest-neighbor sampled down to just 16 by 16 pixels; each blossom should read in only 3 to 5 logical pixels. Scatter a few small genuinely transparent cutout holes between leaves across the texture (roughly 10 to 18 percent of the canvas, actual PNG alpha), with leafy material reaching all four edges and corners so it tiles as a cubical canopy. Use clustered highlights and dark shadows in the foliage. Show only one texture covering the square, flush to the canvas boundary with no padding, border, lettering, checkerboard, smooth gradients, perspective, branch, isolated bouquet, or big central flower. Deep blue and cool azure leaves with bright icy-cyan, angular crystal-shaped flowers and pale ice highlights. Sparse bloom: show only 2 or 3 tiny, widely spaced blossoms, with foliage clearly dominating.

### blue_full

- Original copy `originals/blue_full.png`
- Tool output `01a28d6a-bc69-75d3-9cf9-a1205c7bb2d6/exec-a4df0151-0a9e-451c-b979-89d6fe89a86a.png`
- Original SHA-256 `c93fa9245cdc1ff960ee5972678f202915713134bf4826f371015d914a80bca3`

Create one original Minecraft mod block-face texture for a blooming Archwood tree. This is an edge-to-edge square canopy texture, a flat close-up field of overlapping tiny clusters of leaves with blossoms growing among them. Match the visual density of a classic 16 by 16 pixel voxel foliage block. Build the picture on a strict 16 by 16 logical grid enlarged at integer scale across the entire square canvas. Use large flat hard-edged square pixels and a limited hand-pixel-art palette. The picture will be nearest-neighbor sampled down to just 16 by 16 pixels; each blossom should read in only 3 to 5 logical pixels. Scatter a few small genuinely transparent cutout holes between leaves across the texture (roughly 10 to 18 percent of the canvas, actual PNG alpha), with leafy material reaching all four edges and corners so it tiles as a cubical canopy. Use clustered highlights and dark shadows in the foliage. Show only one texture covering the square, flush to the canvas boundary with no padding, border, lettering, checkerboard, smooth gradients, perspective, branch, isolated bouquet, or big central flower. Deep blue and cool azure leaves with bright icy-cyan, angular crystal-shaped flowers and pale ice highlights. Full bloom: show about 7 to 9 small, scattered blossoms across the entire tile including near its edges, comfortably intermixed with visible foliage.

### purple_sparse

- Original copy `originals/purple_sparse.png`
- Tool output `01a28d6a-bc69-75d3-9cf9-a1205c7bb2d6/exec-43b8e4f1-ebeb-4b67-9e40-c48f7e31b46b.png`
- Original SHA-256 `e6c3a4b35867633473a8f173bc18ac7d086f7f8aaeedaca79ef12deffeda5b9d`

Create one original Minecraft mod block-face texture for a blooming Archwood tree. This is an edge-to-edge square canopy texture, a flat close-up field of overlapping tiny clusters of leaves with blossoms growing among them. Match the visual density of a classic 16 by 16 pixel voxel foliage block. Build the picture on a strict 16 by 16 logical grid enlarged at integer scale across the entire square canvas. Use large flat hard-edged square pixels and a limited hand-pixel-art palette. The picture will be nearest-neighbor sampled down to just 16 by 16 pixels; each blossom should read in only 3 to 5 logical pixels. Scatter a few small genuinely transparent cutout holes between leaves across the texture (roughly 10 to 18 percent of the canvas, actual PNG alpha), with leafy material reaching all four edges and corners so it tiles as a cubical canopy. Use clustered highlights and dark shadows in the foliage. Show only one texture covering the square, flush to the canvas boundary with no padding, border, lettering, checkerboard, smooth gradients, perspective, branch, isolated bouquet, or big central flower. Deep plum and violet leaves with light lavender star-shaped flowers and bright lilac highlights. Sparse bloom: show only 2 or 3 tiny, widely spaced blossoms, with foliage clearly dominating.

### purple_full

- Original copy `originals/purple_full.png`
- Tool output `01a28d6a-bc69-75d3-9cf9-a1205c7bb2d6/exec-a2025d8f-b571-4752-bf54-42b565cc9af9.png`
- Original SHA-256 `d370722d1e0611a4e84167561ec0bdcb9fcfd3427c056210c18b253eb5d93201`

Create one original Minecraft mod block-face texture for a blooming Archwood tree. This is an edge-to-edge square canopy texture, a flat close-up field of overlapping tiny clusters of leaves with blossoms growing among them. Match the visual density of a classic 16 by 16 pixel voxel foliage block. Build the picture on a strict 16 by 16 logical grid enlarged at integer scale across the entire square canvas. Use large flat hard-edged square pixels and a limited hand-pixel-art palette. The picture will be nearest-neighbor sampled down to just 16 by 16 pixels; each blossom should read in only 3 to 5 logical pixels. Scatter a few small genuinely transparent cutout holes between leaves across the texture (roughly 10 to 18 percent of the canvas, actual PNG alpha), with leafy material reaching all four edges and corners so it tiles as a cubical canopy. Use clustered highlights and dark shadows in the foliage. Show only one texture covering the square, flush to the canvas boundary with no padding, border, lettering, checkerboard, smooth gradients, perspective, branch, isolated bouquet, or big central flower. Deep plum and violet leaves with light lavender star-shaped flowers and bright lilac highlights. Full bloom: show about 7 to 9 small, scattered blossoms across the entire tile including near its edges, comfortably intermixed with visible foliage.
