import os
import sys

# Make "import app" work when pytest is run from ml-service/
sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
