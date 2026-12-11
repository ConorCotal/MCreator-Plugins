package net.conor.mcreatorrestart;

import javax.swing.Icon;
import java.awt.BasicStroke;
import java.awt.Component;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Path2D;

final class RestartIcon implements Icon {
	private static final double SCALE = 0.75;
	private static final Path2D PATH = createPath();

	@Override
	public int getIconWidth() {
		return 18;
	}

	@Override
	public int getIconHeight() {
		return 18;
	}

	@Override
	public void paintIcon(Component component, Graphics graphics, int x, int y) {
		Graphics2D g = (Graphics2D) graphics.create();
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g.translate(x + getIconWidth(), y);
		g.scale(-SCALE, SCALE);
		g.setColor(new Color(232, 45, 55));
		g.fill(PATH);
		g.setColor(new Color(165, 28, 36));
		g.setStroke(new BasicStroke(0.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
		g.draw(PATH);
		g.dispose();
	}

	private static Path2D createPath() {
		Path2D path = new Path2D.Double();
		path.moveTo(17.65, 6.35);
		path.curveTo(16.2, 4.9, 14.2, 4, 12, 4);
		path.curveTo(7.58, 4, 4, 7.58, 4, 12);
		path.curveTo(4, 16.42, 7.58, 20, 12, 20);
		path.curveTo(15.73, 20, 18.84, 17.45, 19.74, 14);
		path.lineTo(17.66, 14);
		path.curveTo(16.84, 16.33, 14.62, 18, 12, 18);
		path.curveTo(8.69, 18, 6, 15.31, 6, 12);
		path.curveTo(6, 8.69, 8.69, 6, 12, 6);
		path.curveTo(13.66, 6, 15.14, 6.69, 16.22, 7.78);
		path.lineTo(13, 11);
		path.lineTo(20, 11);
		path.lineTo(20, 4);
		path.closePath();
		return path;
	}
}
