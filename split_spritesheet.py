import sys
import os
import math
from collections import deque

try:
    from PIL import Image
except ImportError:
    print("Error: Pillow library is not installed.")
    print("Please run: py -m pip install Pillow")
    sys.exit(1)

def color_distance(c1, c2):
    return math.sqrt((c1[0] - c2[0])**2 + (c1[1] - c2[1])**2 + (c1[2] - c2[2])**2)

def main():
    if len(sys.argv) < 2:
        print("Usage: python split_spritesheet.py <path_to_image.png>")
        sys.exit(1)
        
    image_path = sys.argv[1]
    if not os.path.exists(image_path):
        print(f"File not found: {image_path}")
        sys.exit(1)

    print(f"Loading image: {image_path}...")
    try:
        img = Image.open(image_path).convert("RGBA")
    except Exception as e:
        print(f"Error opening image: {e}")
        sys.exit(1)

    cols = 4
    rows = 3
    cell_w = img.width // cols
    cell_h = img.height // rows

    names = [
        "ic_attacker.png", "ic_builder.png", "ic_cannon.png", "ic_death.png",
        "ic_upgrader.png", "ic_wall.png", "ic_arrow.png", "ic_cannonball.png",
        "ic_builder_anim.png", "ic_death_anim.png", "ic_aura.png", "empty.png"
    ]

    output_dir = os.path.join(os.path.dirname(os.path.abspath(__file__)), "app", "src", "main", "res", "drawable")
    if not os.path.exists(output_dir):
        output_dir = os.path.join(os.path.dirname(os.path.abspath(__file__)), "output")
        os.makedirs(output_dir, exist_ok=True)
        print(f"Saving output to fallback directory: {output_dir}")

    target_bg = (255, 0, 255) # Pure Magenta

    index = 0
    for r in range(rows):
        for c in range(cols):
            if index >= len(names):
                break
            
            file_name = names[index]
            if file_name != "empty.png":
                left = c * cell_w
                top = r * cell_h
                right = left + cell_w
                bottom = top + cell_h
                
                print(f"Processing {file_name}...")
                cropped = img.crop((left, top, right, bottom))
                pixels = cropped.load()
                width, height = cropped.width, cropped.height
                removed_count = 0
                
                # STEP 0: Erase Black Grid Lines from Edges
                queue = deque()
                visited = set()
                
                # Seed the absolute edges of the cropped cell
                for x in range(width):
                    queue.append((x, 0))
                    queue.append((x, height - 1))
                for y in range(height):
                    queue.append((0, y))
                    queue.append((width - 1, y))
                    
                while queue:
                    x, y = queue.popleft()
                    if (x, y) in visited:
                        continue
                    visited.add((x, y))
                    
                    p = pixels[x, y]
                    if p[3] > 0:
                        # Check if it's a dark grid line pixel (RGB all < 65)
                        if p[0] < 65 and p[1] < 65 and p[2] < 65:
                            pixels[x, y] = (0, 0, 0, 0)
                            removed_count += 1
                            
                            # Keep moving inward
                            if x > 0: queue.append((x - 1, y))
                            if x < width - 1: queue.append((x + 1, y))
                            if y > 0: queue.append((x, y - 1))
                            if y < height - 1: queue.append((x, y + 1))

                # STEP 1: Global Replacement of Magenta
                for y in range(height):
                    for x in range(width):
                        p = pixels[x, y]
                        if p[3] > 0:
                            dist = color_distance(p[:3], target_bg)
                            if dist < 150.0:
                                pixels[x, y] = (0, 0, 0, 0)
                                removed_count += 1
                            
                # STEP 2: Defringe (Remove dark magenta anti-aliased halos)
                for pass_num in range(3):
                    to_remove = []
                    for y in range(height):
                        for x in range(width):
                            p = pixels[x, y]
                            if p[3] > 0:
                                has_trans = (x == 0 or x == width - 1 or y == 0 or y == height - 1)
                                if not has_trans:
                                    for nx, ny in ((x-1, y), (x+1, y), (x, y-1), (x, y+1)):
                                        if pixels[nx, ny][3] == 0:
                                            has_trans = True
                                            break
                                            
                                if has_trans:
                                    # If Magenta is dominant (High Red and Blue, Low Green), erase it
                                    if p[0] > p[1] + 15 and p[2] > p[1] + 15:
                                        to_remove.append((x, y))
                                        
                    for rx, ry in to_remove:
                        pixels[rx, ry] = (0, 0, 0, 0)
                        removed_count += 1
                                
                dest_path = os.path.join(output_dir, file_name)
                cropped.save(dest_path, "PNG")
                print(f"Saved: {file_name} (Cleaned {removed_count} pixels)")
                
            index += 1

    print("Finished processing all sprites successfully!")

if __name__ == "__main__":
    main()