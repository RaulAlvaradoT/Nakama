import { sourceLabel } from "../lib/catalog";
import type { Source } from "../types/catalog";

interface SourcePickerProps {
  sources: Source[];
  selectedIndex: number;
  onSelect: (index: number) => void;
}

export default function SourcePicker({
  sources,
  selectedIndex,
  onSelect,
}: SourcePickerProps) {
  return (
    <div className="source-picker" role="group" aria-label="Fuentes del episodio">
      {sources.map((source, index) => (
        <button
          key={`${source.url}-${index}`}
          type="button"
          className={`source-chip${index === selectedIndex ? " is-active" : ""}`}
          aria-pressed={index === selectedIndex}
          onClick={() => onSelect(index)}
        >
          {sourceLabel(source)}
        </button>
      ))}
    </div>
  );
}
