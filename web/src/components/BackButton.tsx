import { Link } from "react-router-dom";
import { BackIcon } from "./Icons";

interface BackButtonProps {
  to: string;
  label: string;
  className?: string;
}

export default function BackButton({ to, label, className = "" }: BackButtonProps) {
  return (
    <Link
      className={`icon-back ${className}`.trim()}
      to={to}
      aria-label={label}
    >
      <BackIcon />
    </Link>
  );
}
