import type { HTMLAttributes } from 'react';
import clsx from 'clsx';

export interface CardProps extends HTMLAttributes<HTMLElement> {
  /** Adds the quiet section accent: indigo for College, teal for Skills. */
  section?: 'college' | 'skills';
  as?: 'section' | 'article' | 'div';
}

export function Card({ section, as: Tag = 'section', className, ...rest }: CardProps) {
  return <Tag className={clsx('card', section && `card-${section}`, className)} {...rest} />;
}
