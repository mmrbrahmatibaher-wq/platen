export const KEY_THEMES = [
  { id: 'classic', label: 'Classic silver' },
  { id: 'gold', label: 'Black & gold' },
  { id: 'mint', label: 'Mint cream' },
  { id: 'dark', label: 'Dark' },
  { id: 'wood', label: 'Wood' },
  { id: 'cream', label: 'Cream' },
  { id: 'darkmatter', label: 'Darkmatter Edition' },
];

export const KEY_THEME = {
  classic: { base: '#d5d7db', baseEdge: '#b7bbc2', rim: '#2c3136', face: '#f4f1ea', ink: '#1a1a1a', space: '#f7f4ee', back: '#c62828', backInk: '#fff', bar: '#8d939b', shadow: 'rgba(0,0,0,0.28)' },
  gold: { base: '#1b1b1d', baseEdge: '#0c0c0d', rim: '#c6a15b', face: '#141416', ink: '#f3e6c4', space: '#1c1c1f', back: '#8e1b1b', backInk: '#f6e7c1', bar: '#a68545', shadow: 'rgba(0,0,0,0.55)' },
  mint: { base: '#d7e4d4', baseEdge: '#b7cbb4', rim: '#3e5344', face: '#f7f1e4', ink: '#243028', space: '#fffaf0', back: '#c44536', backInk: '#fff', bar: '#7f9784', shadow: 'rgba(40,60,40,0.25)' },
  dark: { base: '#2a2d31', baseEdge: '#1a1c1f', rim: '#0e1012', face: '#3a3f46', ink: '#f2f2f2', space: '#444a52', back: '#d64545', backInk: '#fff', bar: '#6d747c', shadow: 'rgba(0,0,0,0.45)' },
  wood: { base: '#8a5a32', baseEdge: '#6a4222', rim: '#3a2414', face: '#f3e6d0', ink: '#2a1a10', space: '#f7edd9', back: '#a33b2b', backInk: '#fff', bar: '#c4a574', shadow: 'rgba(40,20,8,0.35)' },
  cream: { base: '#e4e4e6', baseEdge: '#c8c8cc', rim: '#8d9198', face: '#f4f1ea', ink: '#1a1a1a', space: '#f2f2f4', back: '#c62828', backInk: '#fff', bar: '#8d939b', shadow: 'rgba(0,0,0,0.22)' },
  darkmatter: { base: '#1c1c20', baseEdge: '#0c0c0e', rim: '#8e9bb0', face: '#141416', ink: '#f2f2f2', space: '#222226', back: '#e24b4b', backInk: '#fff', bar: '#6d747c', shadow: 'rgba(0,0,0,0.55)' },
};

export function keyTheme(id) {
  return KEY_THEME[id] || KEY_THEME.classic;
}
