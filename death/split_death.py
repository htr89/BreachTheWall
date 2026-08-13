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

def process_death(input_path="death.png"):
    # Output to the drawable folder
    output_dir = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))), "app", "src", "main", "res", "drawable")
    
    if not os.path.exists(input_path):
        print(f"Error: {input_path} not found. Please place it in the same directory.")
        return

    if not os.path.exists(output_dir):
        os.makedirs(output_dir, exist_ok=True)

    img = Image.open(input_path).convert("RGBA")
    width, height = img.size

    # 2x2 Grid for 4 frames
    cols = 2
    rows = 2
    cell_w = width // cols
    cell_h = height // rows

    target_bg = (255, 0, 255)
    frame_index = 0

    for row in range(rows):
        for col in range(cols):
            left = col * cell_w
            top = row * cell_h
            right = left + cell_w
            bottom = top + cell_h
            
            cell = img.crop((left, top, right, bottom))
            pixels = cell.load()
            c_width, c_height = cell.width, cell.height
            removed_count = 0
            
            # STEP 0: Erase Black Grid Lines from Edges
            queue = deque()
            visited = set()
            
            for x in range(c_width):
                queue.append((x, 0))
                queue.append((x, c_height - 1))
            for y in range(c_height):
                queue.append((0, y))
                queue.append((c_width - 1, y))
                
            while queue:
                x, y = queue.popleft()
                if (x, y) in visited:
                    continue
                visited.add((x, y))
                
                p = pixels[x, y]
                if p[3] > 0:
                    if p[0] < 65 and p[1] < 65 and p[2] < 65:
                        pixels[x, y] = (0, 0, 0, 0)
                        removed_count += 1
                        
                        if x > 0: queue.append((x - 1, y))
                        if x < c_width - 1: queue.append((x + 1, y))
                        if y > 0: queue.append((x, y - 1))
                        if y < c_height - 1: queue.append((x, y + 1))

            # STEP 1: Global Replacement of Magenta
            for y in range(c_height):
                for x in range(c_width):
                    p = pixels[x, y]
                    if p[3] > 0:
                        dist = color_distance(p[:3], target_bg)
                        if dist < 150.0:
                            pixels[x, y] = (0, 0, 0, 0)
                            removed_count += 1
                        
            # STEP 2: Defringe
            for pass_num in range(3):
                to_remove = []
                for y in range(c_height):
                    for x in range(c_width):
                        p = pixels[x, y]
                        if p[3] > 0:
                            has_trans = (x == 0 or x == c_width - 1 or y == 0 or y == c_height - 1)
                            if not has_trans:
                                for nx, ny in ((x-1, y), (x+1, y), (x, y-1), (x, y+1)):
                                    if pixels[nx, ny][3] == 0:
                                        has_trans = True
                                        break
                                        
                            if has_trans:
                                if p[0] > p[1] + 15 and p[2] > p[1] + 15:
                                    to_remove.append((x, y))
                                    
                for rx, ry in to_remove:
                    pixels[rx, ry] = (0, 0, 0, 0)
                    removed_count += 1
            
            filename = f"ic_death_anim_{frame_index}.png"
            out_path = os.path.join(output_dir, filename)
            cell.save(out_path, "PNG")
            print(f"Saved {filename} (Cleaned {removed_count} pixels)")
            frame_index += 1

if __name__ == "__main__":
    import argparse
    parser = argparse.ArgumentParser(description='Split 2x2 death spritesheet and remove magenta.')
    parser.add_argument('--input', default='death.png', help='Input spritesheet path')
    args = parser.parse_args()
    process_death(args.input)
