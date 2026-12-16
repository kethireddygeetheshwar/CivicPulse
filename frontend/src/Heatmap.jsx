import { useEffect, useRef } from 'react';
import L from 'leaflet';
export default function Heatmap({ cells }) {
  const container = useRef(null);
  useEffect(() => {
    const map = L.map(container.current).setView([20.59, 78.96], 5);
    L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png', { attribution: '&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a> contributors', maxZoom: 19 }).addTo(map);
    const bounds = [];
    cells.forEach(c => {
      bounds.push([c.latitude, c.longitude]);
      const text = document.createElement('span'); text.textContent = `${c.ward}: ${c.count} open issue${c.count === 1 ? '' : 's'}`;
      L.circleMarker([c.latitude, c.longitude], { radius: Math.min(32, 8 + Math.sqrt(c.count) * 5), color: '#62519b', fillColor: '#9b86d0', fillOpacity: Math.min(.85, .3 + c.count / 20), weight: 1 }).bindPopup(text).addTo(map);
    });
    if (bounds.length) map.fitBounds(bounds, { padding: [35, 35], maxZoom: 16 });
    return () => map.remove();
  }, [cells]);
  return <><div ref={container} className="ward-map" aria-label="Geographic density of open neighborhood issues"/><p className="small text-secondary mt-2">Larger circles indicate more open reports. Locations are grouped to 0.001° cells; up to 2,000 busiest cells are shown.</p></>;
}
